/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.service.autofill

import android.annotation.TargetApi
import android.app.assist.AssistStructure
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap.Config
import android.graphics.BitmapFactory
import android.os.Build
import android.service.autofill.Dataset
import android.service.autofill.FillResponse
import android.service.autofill.SaveInfo
import android.view.View
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import com.keepassdroid.database.PwEntry
import com.keepassdroid.database.PwEntryV4
import com.keepassdroid.database.PwIconCustom
import com.keepassdroid.database.PwIconStandard
import com.lyy.keepassa.R
import com.lyy.keepassa.service.autofill.model.AutoFillFieldMetadataCollection
import com.lyy.keepassa.util.IconUtil
import com.lyy.keepassa.util.KdbUtil
import com.lyy.keepassa.util.totp.OtpUtil
import com.lyy.keepassa.view.launcher.LauncherActivity
import com.lyy.keepassa.view.search.AutoFillEntrySearchActivity
import com.lyy.keepassa.widget.toPx
import java.util.regex.Pattern
import timber.log.Timber

/**
 * This is a class containing helper methods for building Autofill Datasets and Responses.
 */
@TargetApi(Build.VERSION_CODES.O)
object AutoFillHelper {
  val TAG = javaClass.simpleName

  /**
   * 数据库没打开时的view
   * @param packageName 当前应用的包名（keepassA的包名)
   */
  private fun newRemoteViews(
    context: Context,
    packageName: String,
    remoteViewsText: String,
    @DrawableRes drawableId: Int
  ): RemoteViews {
    val rev = RemoteViews(packageName, R.layout.item_auto_fill)
    rev.setTextViewText(R.id.text, remoteViewsText)
    rev.setImageViewResource(R.id.img, drawableId)
    rev.setViewVisibility(R.id.hint, View.GONE)
    return rev
  }

  /**
   * Not autofill dataset
   */
  private fun notAutoFill(
    context: Context,
    apkPageName: String
  ): Dataset {
    val rev = RemoteViews(context.packageName, R.layout.item_auto_fill)
    rev.setTextViewText(R.id.text, context.resources.getString(R.string.cur_app_not_autofill))
    IconUtil.getAppIcon(context, apkPageName)
      ?.let {
        rev.setImageViewBitmap(R.id.img, it)
      }
//    rev.setOnClickResponse()
    rev.setViewVisibility(R.id.hint, View.GONE)
    val db = Dataset.Builder(rev)

    return db.build()
  }

  /**
   * use other entry, click the entry, jump to the search activity
   */
  private fun otherEntry(
    context: Context,
    apkPageName: String,
    tempFillId: AutofillId,
    structure: AssistStructure
  ): Dataset {
    val rev = RemoteViews(context.packageName, R.layout.item_auto_fill)
    rev.setTextViewText(R.id.text, context.resources.getString(R.string.other))
    rev.setViewVisibility(R.id.hint, View.GONE)
    IconUtil.getBitmapFromDrawable(context, R.drawable.ic_search, 20.toPx())?.let {
      rev.setImageViewBitmap(R.id.img, it)
    }

    val sender = AutoFillEntrySearchActivity.createSearchPending(context, apkPageName, structure)
    rev.setOnClickPendingIntent(
      R.id.llContent,
      sender
    )

//    newSaveResponse(context, metadata, sender)

    val db = Dataset.Builder(rev)
    db.setValue(tempFillId, AutofillValue.forText(""))
    return db.build()
  }

  /**
   * 创建填充数据，填充用户名，密码
   * @param dataSetAuth true 验证通过
   * @param apkPageName 第三方apk包名
   */
  private fun newDataSet(
    context: Context,
    metadataList: AutoFillFieldMetadataCollection,
    entry: PwEntry?,
    dataSetAuth: Boolean,
    apkPageName: String
  ): Dataset? {
    if (entry == null) {
      return null
    }

    val dataSetBuilder: Dataset.Builder
    if (!dataSetAuth) {
      dataSetBuilder = Dataset.Builder(
        buildRemoteView(
          context,
          entry.title,
          if (entry is PwEntryV4) entry.customIcon else null,
          entry.icon,
          entry.username
        )
      )
      // 设置点击事件，用于数据库没有打开的情况
      val sender = LauncherActivity.getAuthDbIntentSender(context, apkPageName)
      dataSetBuilder.setAuthentication(sender)
    } else {
      dataSetBuilder = Dataset.Builder(
        buildRemoteView(
          context,
          entry.title,
          if (entry is PwEntryV4) entry.customIcon else null,
          entry.icon,
          entry.username
        )
      )
    }
    // 填充数据
    val setValueAtLeastOnce = applyDataInfoToFields(entry, metadataList, dataSetBuilder)
    if (setValueAtLeastOnce) {
      return dataSetBuilder.build()
    }
    return null
  }

  /**
   * 「忽略此应用」数据集：经 [com.lyy.keepassa.view.autofill.AutoFillIgnoreAppActivity] 确认后，
   * 该应用不再弹出自动填充
   */
  private fun ignoreAppDataset(
    context: Context,
    metadataList: AutoFillFieldMetadataCollection,
    apkPageName: String
  ): Dataset {
    val rev = RemoteViews(context.packageName, R.layout.item_auto_fill)
    rev.setTextViewText(R.id.text, context.resources.getString(R.string.autofill_ignore_app_entry))
    rev.setViewVisibility(R.id.hint, View.GONE)
    IconUtil.getBitmapFromDrawable(context, R.drawable.ic_block, 20.toPx())?.let {
      rev.setImageViewBitmap(R.id.img, it)
    }
    val sender = com.lyy.keepassa.view.autofill.AutoFillIgnoreAppActivity
        .getIntentSender(context, apkPageName)
    return Dataset.Builder(rev)
        .setAuthentication(sender)
        .also { builder ->
          metadataList.autoFillIds.forEach { autofillId ->
            builder.setValue(autofillId, null, rev)
          }
        }
        .build()
  }

  /**
   * 构建用户名view
   */
  private fun buildRemoteView(
    context: Context,
    title: String,
    customIcon: PwIconCustom?,
    icon: PwIconStandard,
    account: String
  ): RemoteViews {
    val rev = RemoteViews(context.packageName, R.layout.item_auto_fill)
    rev.setTextViewText(R.id.text, title)
    rev.setViewVisibility(R.id.hint, if (account.isBlank()) View.GONE else View.VISIBLE)
    rev.setTextViewText(R.id.hint, account)
    if (customIcon?.imageData != null && customIcon.imageData.isNotEmpty()) {
      val byte = customIcon.imageData
      val option = BitmapFactory.Options()
      option.inPreferredConfig = Config.RGB_565
      option.inDensity = 480
      rev.setImageViewBitmap(R.id.img, BitmapFactory.decodeByteArray(byte, 0, byte.size, option))
    } else {
      rev.setImageViewResource(R.id.img, IconUtil.getIconById(icon.iconId))
    }
    return rev
  }

  /**
   * 如果不返回SaveInfo，系统是不会触发保存的
   */
  fun newSaveResponse(
    context: Context,
    metadataList: AutoFillFieldMetadataCollection,
    sender: IntentSender,
    apkPageName: String
  ): FillResponse {
    val responseBuilder = FillResponse.Builder()
    val presentation = newRemoteViews(
      context,
      context.packageName,
      context.getString(R.string.autofill_sign_in_prompt),
      R.mipmap.ic_launcher
    )
    responseBuilder.setAuthentication(metadataList.autoFillIds.toTypedArray(), sender, presentation)
    // 锁定/未匹配场景的弹窗也能直接忽略该应用的自动填充
    responseBuilder.addDataset(ignoreAppDataset(context, metadataList, apkPageName))
    val dataSetBuild = Dataset.Builder()
    val notUsed = RemoteViews(context.packageName, android.R.layout.simple_list_item_1)
    val b = applySaveInfoToFields(metadataList, dataSetBuild, notUsed)
    Timber.d("newSaveResponse applyToFields -> $b")
    if (b) {
      responseBuilder.addDataset(dataSetBuild.build())
    }

    /*
     * 触发系统保存弹窗的条件：
     * 1、activity 必须要关闭
     * 2、editText 中的值必须有更改。如果editText中已经设置了text，这时直接登陆的话，是不会触发弹框的
     * 3、必须设置DataSet
     * 4、也可以手动触发，不需要等待activity关闭，但是需要设置setTriggerId
     */
    val sbi = SaveInfo.Builder(metadataList.saveType, metadataList.autoFillIds.toTypedArray())
//        .setOptionalIds(metadataList.autoFillIds.toTypedArray())
      .setFlags(SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE)
      .build()

    responseBuilder.setSaveInfo(sbi)

    return responseBuilder.build()
  }

  fun newAuthResponse(
    context: Context,
    autofillIds: Array<AutofillId>,
    sender: IntentSender
  ): FillResponse {
    val responseBuilder = FillResponse.Builder()
    val presentation = newRemoteViews(
      context,
      context.packageName,
      context.getString(R.string.autofill_sign_in_prompt),
      R.mipmap.ic_launcher
    )
    responseBuilder.setAuthentication(autofillIds, sender, presentation)
    return responseBuilder.build()
  }

  fun newDatasetAuthResponse(
    context: Context,
    autofillIds: Array<AutofillId>,
    sender: IntentSender
  ): FillResponse {
    val responseBuilder = FillResponse.Builder()
    val presentation = newRemoteViews(
      context,
      context.packageName,
      context.getString(R.string.autofill_sign_in_prompt),
      R.mipmap.ic_launcher
    )
    responseBuilder.addDataset(
      Dataset.Builder(presentation)
        .setAuthentication(sender)
        .also { datasetBuilder ->
          autofillIds.forEach { autofillId ->
            datasetBuilder.setValue(autofillId, null, presentation)
          }
        }
        .build()
    )
    return responseBuilder.build()
  }

  fun newSearchResponse(
    context: Context,
    autofillIds: Array<AutofillId>,
    sender: IntentSender
  ): FillResponse {
    val responseBuilder = FillResponse.Builder()
    val presentation = newRemoteViews(
      context,
      context.packageName,
      context.getString(R.string.search),
      R.drawable.ic_search
    )
    responseBuilder.setAuthentication(autofillIds, sender, presentation)
    return responseBuilder.build()
  }

  fun newDatasetSearchResponse(
    context: Context,
    autofillIds: Array<AutofillId>,
    sender: IntentSender
  ): FillResponse {
    val responseBuilder = FillResponse.Builder()
    val presentation = newRemoteViews(
      context,
      context.packageName,
      context.getString(R.string.search),
      R.drawable.ic_search
    )
    responseBuilder.addDataset(
      Dataset.Builder(presentation)
        .setAuthentication(sender)
        .also { datasetBuilder ->
          autofillIds.forEach { autofillId ->
            datasetBuilder.setValue(autofillId, null, presentation)
          }
        }
        .build()
    )
    return responseBuilder.build()
  }

  internal fun newSingleFieldFallbackResponse(
    context: Context,
    entries: MutableList<PwEntry>?,
    apkPageName: String,
    fallbackId: AutofillId,
    fallbackRole: BrowserFormFieldRole?,
    disableDatasetFiltering: Boolean = false
  ): FillResponse? {
    if (entries.isNullOrEmpty()) {
      return null
    }

    val responseBuilder = FillResponse.Builder()
    var added = false
    entries.forEach { entry ->
      val presentation = buildRemoteView(
        context,
        entry.title,
        if (entry is PwEntryV4) entry.customIcon else null,
        entry.icon,
        entry.username
      )
      val dataSetBuilder = Dataset.Builder(presentation)
      val value = if (fallbackRole == BrowserFormFieldRole.PASSWORD) {
        KdbUtil.getPassword(entry)
      } else {
        KdbUtil.getUserName(entry)
      }
      if (disableDatasetFiltering) {
        dataSetBuilder.setValue(
          fallbackId,
          AutofillValue.forText(value),
          null as Pattern?,
          presentation
        )
      } else {
        dataSetBuilder.setValue(fallbackId, AutofillValue.forText(value))
      }
      responseBuilder.addDataset(dataSetBuilder.build())
      added = true
    }

    return if (added) {
      responseBuilder.build()
    } else {
      Timber.d("No entries available for single field fallback.")
      null
    }
  }

  /**
   * @param dataSetAuth true 验证通过
   * @param apkPageName 第三方apk包名
   */
  fun newResponse(
    context: Context,
    dataSetAuth: Boolean,
    metadata: AutoFillFieldMetadataCollection,
    entries: MutableList<PwEntry>?,
    apkPageName: String,
    structure: AssistStructure
  ): FillResponse? {
    val responseBuilder = FillResponse.Builder()

    var addedDataset = false
    entries?.forEach { entry ->
      val dataSet = newDataSet(context, metadata, entry, dataSetAuth, apkPageName)
      dataSet?.let {
        responseBuilder.addDataset(it)
        addedDataset = true
      }
    }
//    // user editText add other item
//    responseBuilder.addDataset(metadata.tempUserFillId?.let {
//      otherEntry(
//          context,
//          apkPageName,
//          it,
//          structure
//      )
//    })
//    // pass editText add other item
//    responseBuilder.addDataset(metadata.tempPassFillId?.let {
//      otherEntry(
//          context,
//          apkPageName,
//          it,
//          structure
//      )
//    })

    if (metadata.saveType != 0) {
      val autoFillIds = metadata.autoFillIds
      // 设置触发保存的类型
      responseBuilder.setSaveInfo(
        SaveInfo.Builder(
          metadata.saveType,
          autoFillIds.toTypedArray()
        )
          .build()
      )
    }

//      val rev = RemoteViews(context.packageName, R.layout.item_auto_fill)
//      rev.setTextViewText(R.id.text, context.resources.getString(R.string.other))
//
//      IconUtil.getBitmapFromDrawable(context,  R.drawable.ic_search, 20.toPx())?.let {
//        rev.setImageViewBitmap(R.id.img, it)
//      }
////      rev.setIntent(R.id.llContent, )
//      rev.setOnClickPendingIntent(R.id.text, PendingIntent.getBroadcast(
//        context,
//        1,
//        Intent(AutoFillClickReceiver.ACTION_CLICK_OTHER),
//        PendingIntent.FLAG_UPDATE_CURRENT
//      ))
//
//      setTextColor(rev, context)
//      responseBuilder.setHeader(rev)

    return if (addedDataset) {
      // 已有条目数据集时附加"忽略此应用"入口；无条目时保持原有的 null 响应行为
      responseBuilder.addDataset(ignoreAppDataset(context, metadata, apkPageName))
      responseBuilder.build()
    } else {
      Timber.d("No datasets available for autofill response.")
      null
    }
  }

  fun isValidHint(hint: String?): Boolean {
    if (hint.isNullOrEmpty()){
      return  false
    }
    if (hint.contains("user", true) || hint.contains("pass")) {
      return true
    }

    when (hint) {
      View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_DATE,
      View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_DAY,
      View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_MONTH,
      View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_YEAR,
      View.AUTOFILL_HINT_CREDIT_CARD_NUMBER,
      View.AUTOFILL_HINT_CREDIT_CARD_SECURITY_CODE,
      View.AUTOFILL_HINT_EMAIL_ADDRESS,
      View.AUTOFILL_HINT_PHONE,
      View.AUTOFILL_HINT_NAME,
      View.AUTOFILL_HINT_PASSWORD,
      View.AUTOFILL_HINT_POSTAL_ADDRESS,
      View.AUTOFILL_HINT_POSTAL_CODE,
      View.AUTOFILL_HINT_USERNAME,
      ->
        return true
      else ->
        return false
    }
  }

  /**
   * 将数据填充到FillResponse中
   */
  private fun applyDataInfoToFields(
    pwEntry: PwEntry,
    autoFillFieldMetadataList: AutoFillFieldMetadataCollection,
    dataSetBuilder: Dataset.Builder
  ): Boolean {
    var setValueAtLeastOnce = false
    val totp = if (pwEntry is PwEntryV4) {
      OtpUtil.getOtpPass(pwEntry).second
    } else {
      null
    }
    for (hint in autoFillFieldMetadataList.allAutoFillHints) {
      val fillFields = autoFillFieldMetadataList.getFieldsForHint(hint) ?: continue
      loop@ for (fillField in fillFields) {
        val fillId = fillField.autoFillId ?: break
        val fillType = fillField.autoFillType
        Timber.w("applyDataInfoToFields, autoFill type -> $fillType, autoFillId -> $fillId")
        when (fillType) {
          View.AUTOFILL_TYPE_LIST -> {
            if (fillField.autoFillField.textValue.isNullOrEmpty()) {
              continue@loop
            }

            val listValue = fillField.getAutoFillOptionIndex(fillField.autoFillField.textValue!!)
            if (listValue != 1) {
              dataSetBuilder.setValue(fillId, AutofillValue.forList(listValue))
              setValueAtLeastOnce = true
            }
          }

          View.AUTOFILL_TYPE_DATE -> {
            fillField.autoFillField.dateValue ?: continue@loop

            dataSetBuilder.setValue(
              fillId,
              AutofillValue.forDate(fillField.autoFillField.dateValue!!)
            )
            setValueAtLeastOnce = true
          }

          View.AUTOFILL_TYPE_TEXT -> {
            val textValue = AutofillTextValuePolicy.valueForRole(
              role = fillField.fieldRole,
              username = KdbUtil.getUserName(pwEntry),
              password = KdbUtil.getPassword(pwEntry),
              totp = totp
            ) ?: continue@loop
            dataSetBuilder.setValue(fillId, AutofillValue.forText(textValue))
            setValueAtLeastOnce = true
          }

          View.AUTOFILL_TYPE_TOGGLE -> {
            fillField.autoFillField.toggleValue ?: continue@loop

            dataSetBuilder.setValue(
              fillId,
              AutofillValue.forToggle(fillField.autoFillField.toggleValue!!)
            )
            setValueAtLeastOnce = true
          }
          else -> Timber.w("Invalid autoFill type -> $fillType")
        }
      }
    }
    return setValueAtLeastOnce
  }

  /**
   * 将数据填充到FillResponse中
   */
  private fun applySaveInfoToFields(
    autoFillFieldMetadataList: AutoFillFieldMetadataCollection,
    dataSetBuilder: Dataset.Builder,
    rv: RemoteViews
  ): Boolean {
    var setValueAtLeastOnce = false
    for (hint in autoFillFieldMetadataList.allAutoFillHints) {
      val fillFields = autoFillFieldMetadataList.getFieldsForHint(hint) ?: continue
      loop@ for (fillField in fillFields) {
        val fillId = fillField.autoFillId ?: break
        val fillType = fillField.autoFillType
        Timber.w("applySaveInfoToFields, autoFill type -> $fillType, autoFillId -> $fillId")
        when (fillType) {
          View.AUTOFILL_TYPE_LIST -> {
            if (fillField.autoFillField.textValue.isNullOrEmpty()) {
              continue@loop
            }

            val listValue = fillField.getAutoFillOptionIndex(fillField.autoFillField.textValue!!)
            if (listValue != 1) {
              dataSetBuilder.setValue(fillId, AutofillValue.forList(listValue))
              setValueAtLeastOnce = true
            }
          }

          View.AUTOFILL_TYPE_DATE -> {
            fillField.autoFillField.dateValue ?: continue@loop

            dataSetBuilder.setValue(
              fillId,
              AutofillValue.forDate(fillField.autoFillField.dateValue!!)
            )
            setValueAtLeastOnce = true
          }

          View.AUTOFILL_TYPE_TEXT -> {
            if (fillField.autoFillField.textValue.isNullOrEmpty()) {
              Timber.w("applySaveInfoToFields, textValue is null")
              continue@loop
            }
            dataSetBuilder.setValue(
              fillId,
              AutofillValue.forText(fillField.autoFillField.textValue),
              rv
            )
            setValueAtLeastOnce = true
          }

          View.AUTOFILL_TYPE_TOGGLE -> {
            fillField.autoFillField.toggleValue ?: continue@loop

            dataSetBuilder.setValue(
              fillId,
              AutofillValue.forToggle(fillField.autoFillField.toggleValue!!)
            )
            setValueAtLeastOnce = true
          }
          else -> Timber.w("Invalid autofill type -> $fillType")
        }
      }
    }
    return setValueAtLeastOnce
  }
}
