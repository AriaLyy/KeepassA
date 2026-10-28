/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.text.Html
import android.widget.Button
import androidx.arch.core.executor.ArchTaskExecutor
import androidx.biometric.BiometricPrompt
import androidx.biometric.BiometricPrompt.AuthenticationCallback
import androidx.biometric.BiometricPrompt.AuthenticationResult
import androidx.biometric.BiometricPrompt.CryptoObject
import androidx.biometric.BiometricPrompt.ERROR_NEGATIVE_BUTTON
import androidx.core.content.edit
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import androidx.vectordrawable.graphics.drawable.VectorDrawableCompat
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.KeyStoreUtil
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.AppUtils
import com.keepassdroid.utils.UriUtil
import com.lahm.library.EasyProtectorLib
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseModule
import com.lyy.keepassa.base.Constance
import com.lyy.keepassa.common.PassType
import com.lyy.keepassa.entity.AutoFillParam
import com.lyy.keepassa.entity.DbHistoryRecord
import com.lyy.keepassa.entity.QuickUnLockRecord
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.router.ServiceRouter
import com.lyy.keepassa.util.FingerprintUtil
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.PrivacyAgreementConsent
import com.lyy.keepassa.util.QuickUnLockUtil
import com.lyy.keepassa.util.isAFS
import com.lyy.keepassa.view.dialog.OnMsgBtClickListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.util.UUID
import javax.crypto.Cipher

internal class LauncherModule : BaseModule() {
  private val itemData: MutableLiveData<List<SimpleItemEntity>> = MutableLiveData()
  private val unlockEvent = MutableLiveData<Pair<Boolean, String?>>()
  private val scope = MainScope()
  var autoFillDelegate: IAutoFillFinishDelegate? = null
  var autoFillParam: AutoFillParam? = null

  companion object {
    val HISTORY_ID = 0xA1
  }

  init {
    val pre = BaseApp.APP.getSharedPreferences(Constance.PRE_FILE_NAME, Context.MODE_PRIVATE)
    val startNum = pre.getInt(Constance.PRE_KEY_START_APP_NUM, 0)
    pre.edit {
      putInt(Constance.PRE_KEY_START_APP_NUM, startNum + 1)
    }
  }

  fun isFormAutoFill() = autoFillParam != null

  override fun onCleared() {
    super.onCleared()
    scope.cancel()
  }

  private val keyStoreUtil by lazy {
    KeyStoreUtil()
  }

  private fun isNeedShowPrPrivacyAgreement(): Boolean {
    return PrivacyAgreementConsent.shouldShow()
  }

  fun showPrivacyAgreement(context: Context) {
    if (!isNeedShowPrPrivacyAgreement()) {
      return
    }
    Routerfit.create(DialogRouter::class.java).showMsgDialog(
      msgTitle = context.getString(R.string.privacy_agreement),
      msgContent = Html.fromHtml(context.getString(R.string.privacy_agreement_content_html)),
      enterText = context.getString(R.string.privacy_agreement_accept),
      cancelText = context.getString(R.string.privacy_agreement_exit),
      cancelable = false,
      interceptBackKey = true,
      btnClickListener = object : OnMsgBtClickListener {

        override fun onEnter(v: Button) {
          PrivacyAgreementConsent.acceptCurrentVersion()
          Routerfit.create(ServiceRouter::class.java).getKpaSdkService().initThirdSdk(context)
        }

        override fun onCancel(v: Button) {
          AppUtils.exitApp()
        }
      }
    )
  }

  /**
   * 处理数据库有密码的指纹解锁配置
   * @param prebuiltCipher IO 线程预创建的解密 cipher。Cipher.init 走 keystore2，低端机系统繁忙时
   * 内部会 sleep 重试，主线程同步调用会 ANR（issue b7dc85d1），因此只接受预创建结果，不在主线程重建
   */
  @SuppressLint("RestrictedApi")
  fun showNormalBiometricPrompt(
    fragment: OpenDbFragment,
    record: QuickUnLockRecord?,
    openDbRecord: DbHistoryRecord,
    prebuiltCipher: Cipher? = null
  ) {
    if (isNeedShowPrPrivacyAgreement()) {
      return
    }
    if (!fragment.isAdded) {
      return
    }
    if (record == null) {
      Timber.e("解锁记录为空")
      return
    }
    val resource = fragment.requireContext().resources
    val promptInfo =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(resource.getString(R.string.fingerprint_unlock))
        .setSubtitle(resource.getString(R.string.verify_finger))
        .setNegativeButtonText(resource.getString(R.string.cancel))
        //        .setConfirmationRequired(false)
        .build()

    val biometricPrompt = BiometricPrompt(fragment,
      ArchTaskExecutor.getMainThreadExecutor(),
      object : AuthenticationCallback() {
        override fun onAuthenticationError(
          errorCode: Int,
          errString: CharSequence
        ) {
          if (!fragment.isAdded) {
            Timber.e("Fragment没有被加载")
            return
          }
          val str = if (errorCode == ERROR_NEGATIVE_BUTTON) {
            "${resource.getString(R.string.verify_finger)}${resource.getString(R.string.cancel)}"
          } else {
            resource.getString(R.string.verify_finger_fail)
          }
          HitUtil.snackShort(fragment.getRootView(), str)
          unlockEvent.postValue(Pair(false, null))
        }

        override fun onAuthenticationSucceeded(result: AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          try {
            val auth: CryptoObject? = result.cryptoObject
            val cipher = auth!!.cipher!!
            val pass = QuickUnLockUtil.decryption(
              keyStoreUtil.decryptData(cipher, record.dbPass)
            )
            unlockEvent.postValue(Pair(true, pass))
          } catch (e: Exception) {
            Timber.e(e)
            deleteBiomKey(fragment, openDbRecord)
          }
        }

        override fun onAuthenticationFailed() {
          super.onAuthenticationFailed()
          if (fragment.isAdded) {
            HitUtil.snackShort(
              fragment.getRootView(),
              resource.getString(R.string.verify_finger_fail)
            )
          }
          unlockEvent.postValue(Pair(false, null))
        }
      })
    if (prebuiltCipher == null) {
      // 预创建失败说明密钥/IV 已失效，等价于密钥损坏，清除指纹记录让用户回退密码解锁
      Timber.e("prebuilt decrypt cipher is null, drop biometric record")
      deleteBiomKey(fragment, openDbRecord)
      return
    }
    try {
      // Displays the "log in" prompt.
      biometricPrompt.authenticate(promptInfo, CryptoObject(prebuiltCipher))
    } catch (e: Exception) {
      Timber.e(e)
      deleteBiomKey(fragment, openDbRecord)
    }
  }

  /**
   * 处理数据库有key的指纹解锁配置
   */
  @SuppressLint("RestrictedApi")
  fun showOnlyKeyBiometricPrompt(
    fragment: OpenDbFragment,
    record: QuickUnLockRecord?
  ) {
    if (!fragment.isAdded) {
      return
    }
    if (record == null) {
      Timber.e("解锁记录为空")
      return
    }
    val resource = fragment.requireContext().resources
    val promptInfo =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(resource.getString(R.string.fingerprint_unlock))
        .setSubtitle(resource.getString(R.string.verify_finger))
        .setNegativeButtonText(resource.getString(R.string.cancel))
        //        .setConfirmationRequired(false)
        .build()

    val biometricPrompt = BiometricPrompt(fragment,
      ArchTaskExecutor.getMainThreadExecutor(),
      object : AuthenticationCallback() {
        override fun onAuthenticationError(
          errorCode: Int,
          errString: CharSequence
        ) {
          if (!fragment.isAdded) {
            Timber.e("Fragment没有被加载")
            return
          }
          val str = if (errorCode == ERROR_NEGATIVE_BUTTON) {
            "${resource.getString(R.string.verify_finger)}${resource.getString(R.string.cancel)}"
          } else {
            resource.getString(R.string.verify_finger_fail)
          }
          HitUtil.snackShort(fragment.getRootView(), str)
          unlockEvent.postValue(Pair(false, null))
        }

        override fun onAuthenticationSucceeded(result: AuthenticationResult) {
          super.onAuthenticationSucceeded(result)
          unlockEvent.postValue(Pair(true, null))
        }

        override fun onAuthenticationFailed() {
          super.onAuthenticationFailed()
          if (fragment.isAdded) {
            HitUtil.snackShort(
              fragment.getRootView(),
              resource.getString(R.string.verify_finger_fail)
            )
          }
          unlockEvent.postValue(Pair(false, null))
        }
      })
    biometricPrompt.authenticate(promptInfo)
  }

  fun checkPassType(
    dbPass: String,
    keyPath: String?
  ) {
    if (dbPass.isNotBlank() && !keyPath.isNullOrBlank()) {
      BaseApp.passType = PassType.PASS_AND_KEY
    } else if (dbPass.isNotBlank() && keyPath.isNullOrBlank()) {
      BaseApp.passType = PassType.ONLY_PASS
    } else if (dbPass.isBlank() && !keyPath.isNullOrBlank()) {
      BaseApp.passType = PassType.ONLY_KEY
    }
  }

  private fun deleteBiomKey(
    fragment: OpenDbFragment,
    openDbRecord: DbHistoryRecord
  ) {
    if (!fragment.isAdded) {
      Timber.d("deleteBiomKey fragment isAdded = false")
      return
    }
    val resource = fragment.requireContext().resources
    keyStoreUtil.deleteKeyStore()
    HitUtil.snackLong(fragment.getRootView(), resource.getString(R.string.hint_fingerprint_modify))
    fragment.hideFingerprint()
    deleteFingerprint(openDbRecord.localDbUri)
  }

  /**
   * 安全检查
   */
  fun securityCheck(context: Context) {
    val needCheckEnv = PreferenceManager.getDefaultSharedPreferences(context)
      .getBoolean(context.resources.getString(R.string.set_key_need_root_check), true)
    if (!needCheckEnv) {
      return
    }

    val resources = context.resources
    if (EasyProtectorLib.checkIsRoot()) {
      val vector = VectorDrawableCompat.create(resources, R.drawable.ic_eco, context.theme)
      vector?.setTint(ResUtil.getColor(R.color.red))
      Routerfit.create(DialogRouter::class.java)
        .showMsgDialog(
          msgTitle = ResUtil.getString(R.string.warning),
          msgContent = resources.getString(R.string.warning_rooted),
          showCoverBt = false,
          msgTitleEndIcon = vector
        )
    }
  }

  /**
   * 获取快速解锁记录
   */
  fun getQuickUnlockRecord(
    openDbRecord: DbHistoryRecord,
    fragment: OpenDbFragment
  ): MutableLiveData<Pair<Boolean, String?>> {
    scope.launch(Dispatchers.IO) {
      val dao = BaseApp.appDatabase.quickUnlockDao()
      val record: QuickUnLockRecord? = dao.findRecord(openDbRecord.localDbUri)
      // keystore2 的 Cipher.init 在系统繁忙时会 sleep 重试，必须在 IO 线程完成，主线程只负责弹窗
      val cipher = record?.let { r ->
        runCatching { keyStoreUtil.getDecryptCipher(r.passIv!!) }.getOrNull()
      }

      withContext(Dispatchers.Main) {
        showBiometricPrompt(fragment, record, openDbRecord, cipher)
      }
    }
    return unlockEvent
  }

  private fun showBiometricPrompt(
    fragment: OpenDbFragment,
    quickUnlockRecord: QuickUnLockRecord?,
    openDbRecord: DbHistoryRecord,
    prebuiltCipher: Cipher? = null
  ) {
    if (quickUnlockRecord != null) {
      checkPassType(quickUnlockRecord.dbPass, quickUnlockRecord.keyPath)
    }
    if (BaseApp.passType == PassType.ONLY_KEY) {
      showOnlyKeyBiometricPrompt(fragment, quickUnlockRecord)
      return
    }
    showNormalBiometricPrompt(fragment, quickUnlockRecord, openDbRecord, prebuiltCipher)
  }

  /**
   * 删除指纹解锁记录
   */
  private fun deleteFingerprint(dbUri: String) {
    if (!FingerprintUtil.hasBiometricPrompt(BaseApp.APP)) {
      return
    }
    viewModelScope.launch(Dispatchers.IO) {
      val dao = BaseApp.appDatabase.quickUnlockDao()
      val record = dao.findRecord(dbUri)
      PreferenceManager.getDefaultSharedPreferences(BaseApp.APP)
        .edit {
          putBoolean(BaseApp.APP.getString(R.string.set_quick_unlock), false)
          commit()
        }
      if (record != null) {
        dao.deleteRecord(record)
      }
    }
  }

  /**
   * 检查是否需要启动指纹解锁
   */
  fun isNeedUseFingerprint(dbUri: String) = liveData {
    if (!FingerprintUtil.hasBiometricPrompt(BaseApp.APP)) {
      emit(false)
      return@liveData
    }
    // todo 同名不同网络路径的数据库记录获取有问题
    val needOpen = withContext(Dispatchers.IO) {
      val unlockDao = BaseApp.appDatabase.quickUnlockDao()
      val unLockRecord = unlockDao.findRecord(dbUri)
      if (unLockRecord == null) {
        Timber.d("unLockRecord is null")
        return@withContext false
      }
      Timber.d("uri => ${dbUri}")
      Timber.d("is full unlock = ${unLockRecord.isUseFingerprint}")
      val dbDao = BaseApp.appDatabase.dbRecordDao()
      val dbRecord = dbDao.findRecord(dbUri)
      if (dbRecord == null) {
        Timber.d("dbRecord is null")
        return@withContext false
      }

      return@withContext unLockRecord.isUseFingerprint
    }
    emit(needOpen)
  }

  /**
   * 数据库打开方式
   */
  fun getDbOpenTypeData(context: Context): LiveData<List<SimpleItemEntity>>? {

    val titles = context.resources.getStringArray(R.array.cloud_names)
    val icons = context.resources.obtainTypedArray(R.array.cloud_icons)
    val types = context.resources.getIntArray(R.array.cloud_type_ids)

    val items = ArrayList<SimpleItemEntity>()
    for ((index, title) in titles.withIndex()) {
      val item = SimpleItemEntity()
      item.title = title
      item.id = types[index]
      item.icon = icons.getResourceId(index, 0)
      items.add(item)
    }
    icons.recycle()

    // add history item
    val historyItem = SimpleItemEntity().apply {
      title = context.resources.getString(R.string.history_record)
      id = HISTORY_ID
      icon = R.drawable.ic_history
    }
    items.add(historyItem)

    itemData.postValue(items)
    return itemData
  }

  /**
   * 获取上一次打开的数据信息
   * 对于afs的文件如果uri失效，则删除该uri
   */
  fun getLastOpenDbHistory(context: Context) = liveData {
    val data = withContext(Dispatchers.IO) {
      val dao = BaseApp.appDatabase.dbRecordDao()
      val records = dao.getAllRecord()
      var newRecord: DbHistoryRecord? = null
      val needRemoveRecords = ArrayList<DbHistoryRecord>()
      for (record in records) {
        val localUri = Uri.parse(record.localDbUri)
        if (!UriUtil.checkPermissions(context, localUri) && record.isAFS()) {
          needRemoveRecords.add(record)
          continue
        }
        newRecord = record
        break
      }

      for (record in needRemoveRecords) {
        dao.deleteRecord(record)
      }

      newRecord
    }
    emit(data)
  }
}
