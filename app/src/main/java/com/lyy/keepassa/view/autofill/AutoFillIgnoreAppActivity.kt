/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.view.autofill

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.service.autofill.AutofillIgnoreStore
import com.lyy.keepassa.util.LanguageUtil

/**
 * 自动填充弹窗中"忽略此应用"数据集的确认页；
 * 由 Dataset.setAuthentication 拉起，确认后写入 [AutofillIgnoreStore] 并以 RESULT_CANCELED 结束（不填充任何字段）
 */
class AutoFillIgnoreAppActivity : ComponentActivity() {

  companion object {
    private const val KEY_PKG = "key_autofill_ignore_pkg"

    fun getIntentSender(context: Context, pkg: String): IntentSender {
      val intent = Intent(context, AutoFillIgnoreAppActivity::class.java)
        .putExtra(KEY_PKG, pkg)
      return PendingIntent.getActivity(
          context,
          pkg.hashCode(),
          intent,
          PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
      ).intentSender
    }
  }

  override fun attachBaseContext(newBase: Context) {
    super.attachBaseContext(LanguageUtil.setLanguage(newBase, BaseApp.currentLang))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    val pkg = intent?.getStringExtra(KEY_PKG)
    if (pkg.isNullOrBlank()) {
      finishWithCancel()
      return
    }
    val appLabel = runCatching {
      packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    AlertDialog.Builder(this)
        .setTitle(getString(R.string.autofill_ignore_app_title))
        .setMessage(getString(R.string.autofill_ignore_app_confirm, appLabel))
        .setPositiveButton(R.string.ignore) { _, _ ->
          AutofillIgnoreStore.ignore(pkg)
          Toast.makeText(
              applicationContext,
              getString(R.string.autofill_ignore_app_done, appLabel),
              Toast.LENGTH_SHORT
          ).show()
          finishWithCancel()
        }
        .setNegativeButton(R.string.cancel) { _, _ -> finishWithCancel() }
        .setOnCancelListener { finishWithCancel() }
        .show()
  }

  private fun finishWithCancel() {
    setResult(RESULT_CANCELED)
    finish()
  }
}
