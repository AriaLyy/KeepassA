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

  @Volatile
  private var nativeReady = false

  private val rootDir: String = Utils.getApp().filesDir.absolutePath
  private val logDir = "$rootDir/marssample/log"
  private val cacheDir = "$rootDir/marssample/cache"
  private val logName = "kpa"

  override fun init(context: Context) {
    nativeReady = ENABLE_XLOG && loadNative()
    // 这里以前是「加载失败就 return」，而 release 唯一的 Timber tree 就在下面两行里种，
    // 于是降级路径反而把整个进程的日志关掉了
    if (nativeReady) {
      val xlog = Xlog()
      Log.setLogImp(xlog)
      Log.setConsoleLogOpen(false)
      Log.appenderOpen(Xlog.LEVEL_VERBOSE, Xlog.AppednerModeAsync, cacheDir, logDir, logName, 0)
      setTimberPlant()
    } else {
      Timber.w("xlog 不可用(ENABLE_XLOG=%s)，降级为 logcat 日志", ENABLE_XLOG)
      plantLogcatTree()
    }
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
    if (!nativeReady) {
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

  /**
   * mars 不可用时的兜底 tree。不能复用 [setTimberPlant]——那棵树里的 Log.* 是 mars 的，
   * native 没加载就调会 UnsatisfiedLinkError。debug 下 preInitSdk 已种 DebugTree，跳过免重复。
   */
  private fun plantLogcatTree() {
    if (AppUtils.isAppDebug()) {
      return
    }
    Timber.plant(object : Timber.Tree() {
      override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        android.util.Log.println(priority, tag ?: "KeepassA", message)
        if (priority == android.util.Log.ERROR) {
          Firebase.crashlytics.log(message)
        }
      }
    })
  }
}