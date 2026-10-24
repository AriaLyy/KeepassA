/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.service.feat

import android.content.Context
import com.blankj.utilcode.util.AppUtils
import com.blankj.utilcode.util.Utils
import com.google.firebase.Firebase
import com.google.firebase.crashlytics.crashlytics
import com.tencent.mars.xlog.Log
import com.tencent.mars.xlog.Xlog
import org.joda.time.DateTime
import timber.log.Timber
import timber.log.Timber.DebugTree

object XLogFeature : IFeature {

  // xlog 总开关；native 库加载失败时自动降级为 Timber，不再直接崩溃
  private const val ENABLE_XLOG = true

  private val rootDir: String = Utils.getApp().filesDir.absolutePath
  private val logDir = "$rootDir/marssample/log"
  private val cacheDir = "$rootDir/marssample/cache"
  private val logName = "kpa"

  override fun init(context: Context) {
    if (!ENABLE_XLOG || !loadNative()) {
      Timber.d("xlog init skipped, ENABLE_XLOG = $ENABLE_XLOG")
      return
    }
    val xlog = Xlog()
    Log.setLogImp(xlog)
    Log.setConsoleLogOpen(false)
    Log.appenderOpen(Xlog.LEVEL_VERBOSE, Xlog.AppednerModeAsync, cacheDir, logDir, logName, 0)
    setTimberPlant()
  }

  private fun loadNative(): Boolean = runCatching {
    System.loadLibrary("c++_shared")
    System.loadLibrary("marsxlog")
    true
  }.getOrElse {
    Timber.e(it, "load marsxlog native libs failed")
    false
  }

  fun flush() {
    if (!ENABLE_XLOG) {
      return
    }
    Timber.d("写日志到xlog中")
    Log.appenderFlush()
  }

  fun getLogName(): String {
    val data = DateTime(System.currentTimeMillis())
    return "${logName}_${data.toString("yyyyMMdd")}.xlog"
  }

  fun getLogPath(): String {
    flush()
    return "${logDir}/${getLogName()}"
  }

  private fun setTimberPlant() {
    Timber.plant(object : DebugTree() {
      override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (AppUtils.isAppDebug()) {
          return
        }
        when (priority) {
          android.util.Log.DEBUG -> {
            Log.d(tag, message)
          }
          android.util.Log.VERBOSE -> {
            Log.v(tag, message)
          }
          android.util.Log.WARN -> {
            Log.w(tag, message)
          }
          android.util.Log.INFO -> {
            Log.i(tag, message)
          }
          android.util.Log.ERROR -> {
            Log.e(tag, message)
            Firebase.crashlytics.log(message)
          }
          android.util.Log.ASSERT -> {
            Log.f(tag, message)
          }
        }
      }
    })
  }
}