/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.main

import android.annotation.SuppressLint
import android.app.Activity
import android.app.PendingIntent
import android.app.PendingIntent.FLAG_IMMUTABLE
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.res.AssetManager
import android.os.Build
import android.os.Build.VERSION
import android.os.Build.VERSION_CODES
import android.os.Bundle
import android.view.View
import android.view.autofill.AutofillManager
import androidx.activity.result.contract.ActivityResultContract
import androidx.arch.core.executor.ArchTaskExecutor
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricPrompt.AuthenticationCallback
import androidx.biometric.BiometricPrompt.AuthenticationResult
import androidx.biometric.BiometricPrompt.CryptoObject
import androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.preference.PreferenceManager
import com.alibaba.android.arouter.facade.annotation.Route
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.KeyStoreUtil
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.databinding.DialogQuickUnlockBinding
import com.lyy.keepassa.util.cloud.merge.pending.PendingMergeResumeCoordinator
import com.lyy.keepassa.util.cloud.merge.pending.PendingMergeNotificationManager
import com.lyy.keepassa.entity.AutoFillParam
import com.lyy.keepassa.entity.QuickUnLockRecord
import com.lyy.keepassa.router.ActivityRouter
import com.lyy.keepassa.service.autofill.AutofillBrowserAuthContextStore
import com.lyy.keepassa.service.autofill.AutofillEntryLookup
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.NotificationUtil
import com.lyy.keepassa.util.QuickUnLockUtil
import com.lyy.keepassa.util.isCanOpenQuickLock
import com.lyy.keepassa.view.fingerprint.FingerprintModule
import com.lyy.keepassa.view.launcher.LauncherActivity
import com.lyy.keepassa.view.search.AutoFillEntrySearchActivity
import com.lyy.keepassa.widget.ShortPasswordView
import timber.log.Timber
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import java.io.IOException
import java.util.UUID

/**
 * 快速解锁对话框
 */
@Route(path = "/launcher/quickLock")
class QuickUnlockActivity : BaseActivity<DialogQuickUnlockBinding>() {
  private lateinit var module: FingerprintModule
  private var fingerRecord: QuickUnLockRecord? = null
  private lateinit var keyStoreUtil: KeyStoreUtil

  /**
   * 搜索启动器
   */
  private val searchLauncher =
    registerForActivityResult(object : ActivityResultContract<String, UUID?>() {
      override fun createIntent(context: Context, input: String): Intent {
        return AutoFillEntrySearchActivity.createSearchIntent(
          context,
          AutoFillParam(apkPkgName = input, domain = module.autoFillParam?.domain),
          if (VERSION.SDK_INT >= VERSION_CODES.O) intent.getParcelableExtra(
            AutofillManager.EXTRA_ASSIST_STRUCTURE
          ) as AssistStructure? else null
        )
      }

      override fun parseResult(resultCode: Int, data: Intent?): UUID? {
        if (data == null) {
          return null
        }
        return data.getSerializableExtra(AutoFillEntrySearchActivity.EXTRA_ENTRY_ID) as? UUID
      }
    }) { it ->
      val apkPkgName = module.autoFillParam?.apkPkgName
      if (apkPkgName.isNullOrEmpty()) {
        Timber.e("apkPkgName is null")
        finish()
        return@registerForActivityResult
      }
      // 搜索返回的数据
      if (it == null) {
        setResult(
          Activity.RESULT_OK,
          KeepassAUtil.instance.getFillResponse(this, intent, apkPkgName)
        )
        finish()
        return@registerForActivityResult
      }
      setResult(
        Activity.RESULT_OK,
        BaseApp.KDB.pm.entries[it]?.let {
          KeepassAUtil.instance.getFillResponse(this, intent, it, apkPkgName)
        }
      )
      finish()
    }

  override fun initData(savedInstanceState: Bundle?) {
    module = ViewModelProvider(this)[FingerprintModule::class.java]
    NotificationUtil.startQuickUnlockNotify(this)
    BaseApp.isLocked = true
    initUi()
    module.autoFillParam = intent.getParcelableExtra(LauncherActivity.KEY_AUTO_FILL_PARAM)
    handlePendingMergeNotificationIntent(intent)
  }

  private fun handlePendingMergeNotificationIntent(intent: Intent?) {
    if (intent?.action != PendingMergeNotificationManager.ACTION_RESOLVE_PENDING_MERGE) return
    intent.getStringExtra(PendingMergeNotificationManager.EXTRA_PENDING_MERGE_TASK_ID)
      ?.let(PendingMergeResumeCoordinator::onNotificationClicked)
  }

  private fun initUi() {
    BaseApp.dbRecord?.localDbUri?.let {
      module.getQuickUnlockRecord(it).observe(this, Observer { record ->
        if (record != null) {
          fingerRecord = record
          binding.fingerprint.visibility = View.VISIBLE
          binding.fingerprint.playAnimation()
          keyStoreUtil = KeyStoreUtil()
          binding.fingerprint.setOnClickListener {
            showBiometricPrompt()
          }
          return@Observer
        }
        binding.fingerprint.visibility = View.GONE
      })
    }


    binding.pass.setInputCompleteListener(object : ShortPasswordView.InputCompleteListener {
      override fun inputComplete(text: String) {
        if (QuickUnLockUtil.encryptStr(text) == BaseApp.shortPass) {
          BaseApp.isLocked = false
          PendingMergeResumeCoordinator.onDatabaseUnlocked()
          turnActivity()
          return
        }
        HitUtil.toaskShort(getString(R.string.error_pass))
      }

      override fun invalidContent() {
      }
    })

    val sh = PreferenceManager.getDefaultSharedPreferences(BaseApp.APP)
    val passLen = sh
      .getString(getString(R.string.set_quick_pass_len), "3")!!
      .toString()
      .toInt()

    val value = sh.getString(getString(R.string.set_quick_pass_type), "1")!!
      .toString()
      .toInt()
    binding.title.text =
      resources.getStringArray(R.array.quick_pass_type_entries)[value - 1].format(passLen)

    binding.pass.setPassLen(passLen)

    binding.changeDb.setOnClickListener {
      KeepassAUtil.instance.turnLauncher(LauncherActivity.OPEN_TYPE_OPEN_DB)
    }

    startBgAnim()
  }

  /**
   * 显示验证指纹对话框
   */
  @SuppressLint("RestrictedApi")
  private fun showBiometricPrompt() {
    val promptInfo = BiometricPrompt.PromptInfo.Builder()
      .setTitle(getString(R.string.fingerprint_unlock))
      .setSubtitle(getString(R.string.verify_finger))
      .setNegativeButtonText(getString(R.string.cancel))
//        .setConfirmationRequired(false)
      .build()

    if (fingerRecord == null) {
      Timber.e("解锁记录为空")
      return
    }
    val biometricPrompt = BiometricPrompt(this, ArchTaskExecutor.getMainThreadExecutor(),
      object : AuthenticationCallback() {
        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
          val str = if (errorCode == ERROR_NEGATIVE_BUTTON) {
            "${getString(R.string.verify_finger)}${getString(R.string.cancel)}"
          } else {
            getString(R.string.verify_finger_fail)
          }
          HitUtil.snackShort(mRootView, str)
        }

        override fun onAuthenticationSucceeded(result: AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          turnActivity()
        }

        override fun onAuthenticationFailed() {
          super.onAuthenticationFailed()
          HitUtil.snackShort(mRootView, getString(R.string.verify_finger_fail))
        }
      })
    // keystore2 的 Cipher.init 在系统繁忙时会 sleep 重试，主线程同步调用会 ANR（issue b7dc85d1），切 IO 创建后再弹窗
    lifecycleScope.launch(Dispatchers.IO) {
      val cipher = runCatching { keyStoreUtil.getDecryptCipher(fingerRecord!!.passIv!!) }.getOrNull()
      withContext(Dispatchers.Main) {
        if (cipher == null) {
          Timber.e("create decrypt cipher failed")
          return@withContext
        }
        try {
          biometricPrompt.authenticate(promptInfo, CryptoObject(cipher))
        } catch (e: Exception) {
          Timber.e(e)
        }
      }
    }
  }

  private fun startBgAnim() {
    try {
      binding.anim.setAnimation(
        assets.open("lockedAnim.json", AssetManager.ACCESS_STREAMING),
        "LottieCacheLock"
      )
    } catch (e: IOException) {
      Timber.e(e)
    }
  }

  override fun onResume() {
    super.onResume()
    if (!binding.anim.isAnimating) {
      binding.anim.resumeAnimation()
    }
  }

  override fun onPause() {
    super.onPause()
    if (binding.anim.isAnimating) {
      binding.anim.pauseAnimation()
    }
  }

  /**
   * 解锁成功进入特定页面
   * 如果MainActivity已启动，直接Finish当前
   * 如果MainActivity没有启动，启动MainActivity
   * 如果是自动填充进入，
   */
  private fun turnActivity() {
    BaseApp.isLocked = false
    PendingMergeResumeCoordinator.onDatabaseUnlocked()
    NotificationUtil.startDbOpenNotify(this@QuickUnlockActivity)
    if (intent.getBooleanExtra(LauncherActivity.EXTRA_RETURN_UNLOCK_RESULT, false)) {
      setResult(Activity.RESULT_OK)
      finish()
      return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && BaseApp.KDB != null && module.isAutoFill()) {
      val apkPkgName = module.autoFillParam?.apkPkgName
      if (apkPkgName.isNullOrEmpty()) {
        Timber.e("apkpkgName is null")
        Routerfit.create(ActivityRouter::class.java, this).toMainActivity(
          opt = ActivityOptionsCompat.makeSceneTransitionAnimation(this)
        )
        finish()
        return
      }

      if (module.autoFillParam?.isSave == true) {
        Routerfit.create(ActivityRouter::class.java).toEditEntryActivity(module.autoFillParam!!)
        Timber.i("save entry")
        return
      }

      val authContext = AutofillBrowserAuthContextStore.find(apkPkgName)
      val datas = AutofillEntryLookup.find(
        packageName = apkPkgName,
        domain = module.autoFillParam?.domain ?: authContext?.domain
      )
      // 如果查找不到数据，跳转到搜索页面
      if (datas == null || datas.isEmpty()) {
        searchLauncher.launch(apkPkgName, ActivityOptionsCompat.makeSceneTransitionAnimation(this))
        return
      }
      val data = KeepassAUtil.instance.getFillResponse(this, intent, apkPkgName)
      setResult(Activity.RESULT_OK, data)
      finish()
      return
    }
    // 正常跳转
    Routerfit.create(ActivityRouter::class.java, this).toMainActivity(
      opt = ActivityOptionsCompat.makeSceneTransitionAnimation(this)
    )
    finish()
  }

  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    setIntent(intent)
    handlePendingMergeNotificationIntent(intent)
    binding.pass.clean()
  }

  override fun onBackPressed() {
//    super.onBackPressed()
    moveTaskToBack(true)
  }

  override fun setLayoutId(): Int {
    return R.layout.dialog_quick_unlock
  }

  companion object {

    /**
     * 从通知进入快速解锁页
     */
    internal fun createQuickUnlockPending(context: Context): PendingIntent {
      if (!BaseApp.APP.isCanOpenQuickLock()) {
        return LauncherActivity.createLauncherPending(context)
      }

      return Intent(context, QuickUnlockActivity::class.java).let { notificationIntent ->
        PendingIntent.getActivity(context, LauncherActivity.REQ_CODE_NOTIFICATION, notificationIntent, PendingIntent.FLAG_IMMUTABLE)
      }
    }

    internal fun startQuickUnlockActivity(context: Context, flags: Int = -1) {
      if (!BaseApp.APP.isCanOpenQuickLock()) {
        LauncherActivity.startLauncherActivity(context, flags)
        return
      }

      context.startActivity(Intent(context, QuickUnlockActivity::class.java).apply {
        if (flags != -1) {
          this.flags = flags
        }
      })
    }

    internal fun createQuickUnlockResultIntent(context: Context): Intent {
      return Intent(context, QuickUnlockActivity::class.java).apply {
        putExtra(LauncherActivity.EXTRA_RETURN_UNLOCK_RESULT, true)
      }
    }

    /**
     * 从自动填充快速解锁界面
     */
    internal fun getQuickUnlockSenderForResponse(
      context: Context,
      pkgName: String,
      structure: AssistStructure,
      domain: String? = null
    ): IntentSender {
      if (!BaseApp.APP.isCanOpenQuickLock()) {
        return LauncherActivity.getAuthDbIntentSender(
          context = context,
          apkPackageName = pkgName,
          domain = domain
        )
      }
      val intent = Intent(context, QuickUnlockActivity::class.java).also {
        it.putExtra(
          LauncherActivity.KEY_AUTO_FILL_PARAM,
          AutoFillParam(apkPkgName = pkgName, domain = domain)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          it.putExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE, structure)
        }
      }
      return PendingIntent.getActivity(
        context,
        LauncherActivity.REQ_CODE_AUTOFILL_QUERY,
        intent,
        PendingIntent.FLAG_CANCEL_CURRENT or FLAG_IMMUTABLE
      )
        .intentSender
    }
  }
}
