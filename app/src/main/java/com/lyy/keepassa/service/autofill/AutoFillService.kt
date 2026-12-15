/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.service.autofill

import KDBAutoFillRepository
import android.annotation.TargetApi
import android.app.assist.AssistStructure
import android.content.Context
import android.content.IntentSender
import android.os.Build
import android.os.Build.VERSION_CODES
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.view.autofill.AutofillId
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.ToastUtils
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.entity.AutoFillParam
import com.lyy.keepassa.service.autofill.model.AutoFillFieldMetadataCollection
import com.lyy.keepassa.util.KLog
import com.lyy.keepassa.util.KdbUtil.isNull
import com.lyy.keepassa.util.LanguageUtil
import com.lyy.keepassa.util.PermissionsUtil
import com.lyy.keepassa.util.isCanOpenQuickLock
import com.lyy.keepassa.view.create.entry.CreateEntryActivity
import com.lyy.keepassa.view.launcher.LauncherActivity
import com.lyy.keepassa.view.main.QuickUnlockActivity
import com.lyy.keepassa.view.search.AutoFillEntrySearchActivity
import timber.log.Timber

/**
 * 自动填充服务
 * 官方demo https://github.com/android/input-samples
 * 官方文档：https://developer.android.com/reference/android/service/autofill/AutofillService
 */
@TargetApi(VERSION_CODES.O)
class AutoFillService : AutofillService() {
  /**
   * 接收请求
   */
  override fun onFillRequest(
    request: FillRequest,
    cancellationSignal: CancellationSignal,
    callback: FillCallback
  ) {
    // 按位判断,不能用相等:Chrome 实测下发的手动请求是 flags = 129
    // (FLAG_MANUAL_REQUEST|0x80),相等比较会把手动请求误判成自动请求
    val isManual = request.flags and FillRequest.FLAG_MANUAL_REQUEST != 0
    val fillContext = request.fillContexts[request.fillContexts.size - 1]
    val structure = fillContext.structure
    val apkPackageName = structure.activityComponent.packageName
    // 用户已选择忽略该应用，不再返回任何填充响应
    if (AutofillIgnoreStore.isIgnored(apkPackageName)) {
      Timber.i("onFillRequest(): %s 在自动填充忽略列表中", apkPackageName)
      callback.onSuccess(null)
      return
    }
    val browserStrategy = BrowserAutofillStrategyRegistry.forPackage(apkPackageName)
    val canBackgroundStart = PermissionsUtil.isCanBackgroundStart()
    if (AutofillFillRequestPolicy.shouldCompleteWithNullResponse(
        targetPackageName = apkPackageName,
        servicePackageName = packageName,
        canBackgroundStart = canBackgroundStart
      )
    ) {
      if (!apkPackageName.equals(packageName, ignoreCase = true) && !canBackgroundStart) {
        ToastUtils.showLong(R.string.hint_open_background_start)
      }
      callback.onSuccess(null)
      return
    }

    Timber.d(
      "onFillRequest(): flags = ${request.flags}, requestId = ${request.id}, clientState = ${
        KLog.b(
          request.clientState
        )
      }"
    )
    cancellationSignal.setOnCancelListener {
      Timber.w("Cancel autofill not implemented in this sample.")
    }

    // Parse AutoFill data in Activity
    val parser = StructureParser(structure)
    parser.parseForFill(isManual, apkPackageName)
    val autoFillFields = parser.autoFillFields
    val needAuth = BaseApp.KDB == null || BaseApp.isLocked
    // 证据策略(Chrome/Edge)的自动请求:没有凭证证据的字段不弹任何 UI,兜底只服务手动请求
    val allowUnmarkedFieldPrompts = AutofillFallbackFieldPolicy.allowUnmarkedFieldPrompts(
      isManualRequest = isManual,
      strategyRequiresCredentialEvidence = browserStrategy.requireCredentialEvidence
    )
    val focusedId = fillContext.focusedId
    // 页面别处有登录表单时,点昵称、留言这类无关输入框也不该弹:弹窗锚在聚焦的字段上,
    // 以它自己是不是凭证字段为准
    if (AutofillFocusedFieldPolicy.shouldIgnoreUnclassifiedWebInput(
        strictWebEvidence = !allowUnmarkedFieldPrompts,
        focusedIdIsWebInput = focusedId?.let { parser.webInputAutoFillIds.contains(it) } == true,
        focusedIdIsClassified = focusedId?.let { autoFillFields.autoFillIds.contains(it) } == true
      )
    ) {
      Timber.i("focused web input has no credential evidence, ignore")
      callback.onSuccess(null)
      return
    }

    if (autoFillFields.autoFillIds.size <= 0) {
      val requestFocusedId = focusedId
      val fallbackId = AutofillFallbackFieldPolicy.resolveFallbackAuthPromptId(
        parserFallbackId = parser.authPromptFallbackId,
        requestFocusedId = requestFocusedId,
        requestFocusedIdIsSearchOrUrlField =
          requestFocusedId?.let { parser.searchOrUrlAutoFillIds.contains(it) } ?: false,
        strategyAllowsRequestFocusedIdFallback =
          browserStrategy.allowRequestFocusedIdFallback && allowUnmarkedFieldPrompts,
        strategyAllowsSearchOrUrlRequestFocusedIdFallback =
          browserStrategy.allowSearchOrUrlRequestFocusedIdFallback,
        strategyPrefersRequestFocusedIdForAuthPrompt =
          browserStrategy.preferRequestFocusedIdForAuthPromptFallback
      )
      val fallbackRole = parser.authPromptFallbackRole.takeIf {
        fallbackId != null && fallbackId == parser.authPromptFallbackId
      }
      if (AutofillAuthPromptPolicy.shouldUseFallbackAuthPrompt(
          needAuth = needAuth,
          classifiedFieldCount = autoFillFields.autoFillIds.size,
          hasFallbackFillId = fallbackId != null,
          isWebContext = browserStrategy.isBrowser || parser.domainUrl.isNotBlank()
        )
      ) {
        AutofillBrowserAuthContextStore.remember(
          packageName = apkPackageName,
          strategy = browserStrategy,
          domain = parser.domainUrl,
          metadata = null,
          fallbackId = fallbackId,
          fallbackRole = fallbackRole
        )
        Timber.i("use fallback auth prompt id for locked autofill")
        openFallbackAuthPrompt(
          callback,
          arrayOf(fallbackId!!),
          apkPackageName,
          browserStrategy,
          structure,
          parser.domainUrl.takeIf { it.isNotBlank() }
        )
        return
      }
      if (!needAuth && allowUnmarkedFieldPrompts) {
        rememberCurrentSingleFieldFallback(
          apkPackageName = apkPackageName,
          browserStrategy = browserStrategy,
          domain = parser.domainUrl,
          fallbackId = fallbackId,
          fallbackRole = fallbackRole
        )
        val fallbackResponse = getSingleFieldFallbackResponse(
          apkPackageName = apkPackageName,
          domain = parser.domainUrl,
          browserStrategy = browserStrategy,
          currentFallbackId = fallbackId,
          currentFallbackRole = fallbackRole
        )
        if (fallbackResponse != null) {
          callback.onSuccess(fallbackResponse)
          return
        }
        if (browserStrategy.allowSingleFieldAuthFallback && fallbackId != null) {
          openFallbackSearchPrompt(
            callback,
            arrayOf(fallbackId),
            apkPackageName,
            browserStrategy,
            structure,
            parser.domainUrl.takeIf { it.isNotBlank() }
          )
          return
        }
      }
      Timber.i("autoFillIds is nulll")
      callback.onSuccess(null)
      return
    }

    if (AutofillSearchOrUrlFieldPolicy.shouldIgnoreClassifiedFields(
        classifiedIds = autoFillFields.autoFillIds,
        searchOrUrlIds = parser.searchOrUrlAutoFillIds
      )
    ) {
      Timber.i("ignore search/url only autofill fields")
      callback.onSuccess(null)
      return
    }

    // 如果数据库没打开，或者数据库已经锁定，打开登录页面
    if (needAuth) {
      val isOpenQuickLock = BaseApp.APP.isCanOpenQuickLock()
      AutofillBrowserAuthContextStore.remember(
        packageName = apkPackageName,
        strategy = browserStrategy,
        domain = parser.domainUrl,
        metadata = autoFillFields,
        fallbackId = null,
        fallbackRole = null
      )

      if (BaseApp.KDB == null) {
        openLoginActivity(
          callback,
          autoFillFields,
          apkPackageName,
          structure,
          parser.domainUrl.takeIf { it.isNotBlank() }
        )
        return
      }

      if (isOpenQuickLock) {
        openQuickUnLockActivity(
          callback,
          autoFillFields,
          apkPackageName,
          structure,
          parser.domainUrl.takeIf { it.isNotBlank() }
        )
        return
      }

      openLoginActivity(
        callback,
        autoFillFields,
        apkPackageName,
        structure,
        parser.domainUrl.takeIf { it.isNotBlank() }
      )
      return
    }
    // 获取填充数据
    val datas = AutofillEntryLookup.find(apkPackageName, parser.domainUrl)

    Timber.d("entrySize = ${datas?.size}")
    // 没有匹配的数据，进入搜索界面
    if (datas == null) {
      AutofillBrowserAuthContextStore.remember(
        packageName = apkPackageName,
        strategy = browserStrategy,
        domain = parser.domainUrl,
        metadata = autoFillFields,
        fallbackId = null,
        fallbackRole = null
      )
      openSearchActivity(
        callback,
        autoFillFields,
        apkPackageName,
        structure,
        parser.domainUrl.takeIf { it.isNotBlank() }
      )
      return
    }
    val response =
      AutoFillHelper.newResponse(this, !needAuth, autoFillFields, datas, apkPackageName, structure)
    callback.onSuccess(response)
  }

  private fun getSingleFieldFallbackResponse(
    apkPackageName: String,
    domain: String?,
    browserStrategy: BrowserAutofillStrategy,
    currentFallbackId: AutofillId? = null,
    currentFallbackRole: BrowserFormFieldRole? = null
  ): FillResponse? {
    val fallbackTarget = AutofillSingleFieldFallbackPolicy.resolve(
      strategy = browserStrategy,
      currentFallbackId = currentFallbackId,
      currentFallbackRole = currentFallbackRole,
      currentDomain = domain,
      storedContext = AutofillBrowserAuthContextStore.find(apkPackageName)
    ) ?: return null
    val datas = AutofillEntryLookup.find(
      packageName = apkPackageName,
      domain = fallbackTarget.domain
    )
    return AutoFillHelper.newSingleFieldFallbackResponse(
      context = this,
      entries = datas,
      apkPageName = apkPackageName,
      fallbackId = fallbackTarget.fallbackId,
      fallbackRole = fallbackTarget.fallbackRole,
      disableDatasetFiltering = browserStrategy.disableSingleFieldFallbackDatasetFiltering
    )
  }

  private fun rememberCurrentSingleFieldFallback(
    apkPackageName: String,
    browserStrategy: BrowserAutofillStrategy,
    domain: String?,
    fallbackId: AutofillId?,
    fallbackRole: BrowserFormFieldRole?
  ) {
    if (!browserStrategy.allowSingleFieldAuthFallback || fallbackId == null) {
      return
    }
    AutofillBrowserAuthContextStore.remember(
      packageName = apkPackageName,
      strategy = browserStrategy,
      domain = domain,
      metadata = null,
      fallbackId = fallbackId,
      fallbackRole = fallbackRole
    )
  }

  /**
   * 启动搜索界面
   */
  private fun openSearchActivity(
    callback: FillCallback,
    autofillFields: AutoFillFieldMetadataCollection,
    apkPackageName: String,
    structure: AssistStructure,
    domain: String? = null
  ) {
    callback.onSuccess(
      getAuthResponse(
        autofillFields,
        AutoFillEntrySearchActivity.getSearchIntentSender(this, apkPackageName, structure, domain),
        apkPackageName
      )
    )
  }

  /**
   * 启动快速解锁界面
   */
  private fun openQuickUnLockActivity(
    callback: FillCallback,
    autofillFields: AutoFillFieldMetadataCollection,
    apkPackageName: String,
    structure: AssistStructure,
    domain: String? = null
  ) {
    callback.onSuccess(
      getAuthResponse(
        autofillFields,
        QuickUnlockActivity.getQuickUnlockSenderForResponse(this, apkPackageName, structure, domain),
        apkPackageName
      )
    )
  }

  /**
   * 启动登录界面
   */
  private fun openLoginActivity(
    callback: FillCallback,
    autofillFields: AutoFillFieldMetadataCollection,
    apkPackageName: String,
    structure: AssistStructure,
    domain: String? = null
  ) {
    callback.onSuccess(
      getAuthResponse(
        autofillFields,
        LauncherActivity.getAuthDbIntentSender(this, apkPackageName, structure, domain),
        apkPackageName
      )
    )
  }

  private fun openFallbackAuthPrompt(
    callback: FillCallback,
    autofillIds: Array<AutofillId>,
    apkPackageName: String,
    browserStrategy: BrowserAutofillStrategy,
    structure: AssistStructure,
    domain: String? = null
  ) {
    val sender = if (BaseApp.KDB != null && BaseApp.APP.isCanOpenQuickLock()) {
      QuickUnlockActivity.getQuickUnlockSenderForResponse(this, apkPackageName, structure, domain)
    } else {
      LauncherActivity.getAuthDbIntentSender(this, apkPackageName, structure, domain)
    }
    callback.onSuccess(
      if (browserStrategy.useDatasetAuthenticationForFallbackAuthPrompt) {
        AutoFillHelper.newDatasetAuthResponse(this, autofillIds, sender)
      } else {
        AutoFillHelper.newAuthResponse(this, autofillIds, sender)
      }
    )
  }

  private fun openFallbackSearchPrompt(
    callback: FillCallback,
    autofillIds: Array<AutofillId>,
    apkPackageName: String,
    browserStrategy: BrowserAutofillStrategy,
    structure: AssistStructure,
    domain: String? = null
  ) {
    val sender = AutoFillEntrySearchActivity.getSearchIntentSender(this, apkPackageName, structure, domain)
    callback.onSuccess(
      if (browserStrategy.useDatasetAuthenticationForFallbackSearchPrompt) {
        AutoFillHelper.newDatasetSearchResponse(this, autofillIds, sender)
      } else {
        AutoFillHelper.newSearchResponse(this, autofillIds, sender)
      }
    )
  }

  /**
   * 启动数据库验证界面或数据为空时的匹配界面
   */
  private fun getAuthResponse(
    metadataList: AutoFillFieldMetadataCollection,
    sender: IntentSender,
    apkPackageName: String
  ): FillResponse {
    return AutoFillHelper.newSaveResponse(this, metadataList, sender, apkPackageName)
  }

  /**
   * 保存用户数据
   */
  override fun onSaveRequest(
    request: SaveRequest,
    callback: SaveCallback
  ) {
    if (Build.VERSION.SDK_INT < VERSION_CODES.P) {
      val str = ResUtil.getString(R.string.fail_unsupported_Systems_O)
      callback.onFailure(str)
      ToastUtils.showLong(str)
      return
    }
    val context = request.fillContexts
    val structure = context[context.size - 1].structure
    val apkPackageName = structure.activityComponent.packageName
    // 忽略列表内的应用也不再触发保存提示
    if (AutofillIgnoreStore.isIgnored(apkPackageName)) {
      Timber.i("onSaveRequest(): %s 在自动填充忽略列表中", apkPackageName)
      callback.onSuccess()
      return
    }
    val data = request.clientState
    Timber.d("onSaveRequest(): data=${KLog.b(data)}")

    val parser = StructureParser(structure)
    parser.parseForFill(true, apkPackageName)
    val domain = parser.domainUrl.takeIf { it.isNotBlank() }
    val needAuth = BaseApp.KDB.isNull() || BaseApp.isLocked

    // 如果数据库没打开，需要打开登录页面
    val p = KDBAutoFillRepository.getUserInfo(parser.autoFillFields)
    Timber.d("用户信息：$p")
    if (needAuth) {
      // This api is only at P
      callback.onSuccess(
        LauncherActivity.authAndSaveDb(
          context = this,
          apkPackageName = apkPackageName,
          domain = domain,
          userName = p.first ?: "",
          pass = p.second ?: "",
          if (!BaseApp.KDB.isNull() && BaseApp.APP.isCanOpenQuickLock()) QuickUnlockActivity::class.java else LauncherActivity::class.java
        )
      )
      return
    }
    if (BaseApp.KDB == null) {
      // 用户没有登陆成功，保存失败
      callback.onFailure(getString(R.string.hint_please_open_database))
      return
    }

    // KDBAutoFillRepository.saveDataToKdb(this, apkPackageName, parser.autoFillFields)
    callback.onSuccess(
      CreateEntryActivity.authAndSaveDb(
        this, AutoFillParam(
          apkPkgName = apkPackageName,
          domain = domain,
          saveUserName = p.first ?: "",
          savePass = p.second ?: "",
          isSave = true
        )
      )
    )
  }

  override fun onConnected() {
    Timber.d("onConnected")
  }

  override fun onDisconnected() {
    Timber.d("onDisconnected")
    // W3cHints.curDomainUrl = ""
  }

  override fun attachBaseContext(newBase: Context?) {
    super.attachBaseContext(LanguageUtil.setLanguage(newBase!!, BaseApp.currentLang))
  }
}
