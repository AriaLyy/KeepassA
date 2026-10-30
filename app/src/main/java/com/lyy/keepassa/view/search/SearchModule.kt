/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.search

import androidx.lifecycle.viewModelScope
import com.keepassdroid.database.PwEntry
import com.keepassdroid.database.PwEntryV4
import com.keepassdroid.database.PwGroup
import com.keepassdroid.database.SearchParametersV4
import com.keepassdroid.database.security.ProtectedString
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseModule
import com.lyy.keepassa.entity.AutoFillParam
import com.lyy.keepassa.entity.SearchRecord
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.cloud.DbSynUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class SearchModule : BaseModule() {

  val listData = mutableListOf<SimpleItemEntity>()
  val searchDataFlow = MutableSharedFlow<MutableList<SimpleItemEntity>?>()
  var autoFillParam: AutoFillParam? = null


  fun isFormAutoFill() = autoFillParam != null

  fun getApkPkgName() = autoFillParam?.apkPkgName

  /**
   * 将条目和包名进行关联
   *
   * 1. 已存在相同关联时直接成功返回,避免冗余污染
   * 2. KP2A_URL_1..99 全被占用时回 [DbSynUtil.STATE_FAIL],避免覆盖 slot 1
   */
  fun relevanceEntry(
    pwEntry: PwEntryV4,
    apkPkgName: String,
    callback: (Int) -> Unit
  ) {
    val targetUrl = "androidapp://$apkPkgName"

    // 已关联过同一个包名:跳过写入,直接成功
    if (pwEntry.strings.values.any { it.toString().equals(targetUrl, ignoreCase = true) }) {
      Timber.i("条目已关联过 %s,跳过", targetUrl)
      callback(DbSynUtil.STATE_SUCCEED)
      return
    }

    // 找首个空闲 slot;全部占满则失败,绝不覆盖 slot 1
    var nextId = -1
    for (i in 1 until 100) {
      if (pwEntry.strings["KP2A_URL_$i"] == null) {
        nextId = i
        break
      }
    }
    if (nextId == -1) {
      Timber.e("关联失败,KP2A_URL_1..99 已被占满")
      callback(DbSynUtil.STATE_FAIL)
      return
    }

    pwEntry.strings["KP2A_URL_$nextId"] = ProtectedString(false, targetUrl)
    KpaUtil.kdbHandlerService.saveDbByForeground(callback = callback)
  }

  /**
   * @param searchGroup true 仅搜索条目
   */
  fun searchEntry1(query: String, searchGroup: Boolean) {
    listData.clear()
    val sp = SearchParametersV4()
    val entryList = ArrayList<PwEntry>()
    val groupList = ArrayList<PwGroup>()
    sp.searchString = query
    // 库被锁/清理后搜索仍会触发，KDB 为空时直接回空结果，避免 !! NPE（issue 4cd796d8）
    val pm = BaseApp.KDB?.pm ?: run {
      viewModelScope.launch { searchDataFlow.emit(null) }
      return
    }
    pm.rootGroup.searchEntries(sp, entryList)

    if (searchGroup) {
      searchGroup(query, groupList)
      // 组合群组信息
      for (group in groupList) {
        val item = KeepassAUtil.instance.convertPwGroup2Item(group)
        item.type = SearchAdapter.ITEM_TYPE_GROUP
        listData.add(item)
      }
    }

    // 组合条目信息
    for (entry in entryList) {
      val item = KeepassAUtil.instance.convertPwEntry2Item(entry)
      item.type = SearchAdapter.ITEM_TYPE_ENTRY
      listData.add(item)
    }

    viewModelScope.launch {
      searchDataFlow.emit(listData)
    }
  }

  /**
   * 搜索项目
   * @param includeSettings true 同时搜索应用设置项（仅应用内搜索入口使用，自动填充搜索不搜设置）
   */
  fun searchEntry(query: String, isFromAutoFill: Boolean = false, includeSettings: Boolean = false) {
    listData.clear()
    val sp = SearchParametersV4()
    val entryList = ArrayList<PwEntry>()
    val groupList = ArrayList<PwGroup>()
    sp.searchString = query
    val pm = BaseApp.KDB?.pm ?: run {
      viewModelScope.launch { searchDataFlow.emit(null) }
      return
    }
    pm.rootGroup.searchEntries(sp, entryList)

    /*
      自动填充不搜索群组
     */
    if (isFromAutoFill) {
      searchGroup(query, groupList)

      if (entryList.isEmpty() && groupList.isEmpty()) {
        viewModelScope.launch {
          searchDataFlow.emit(null)
        }
        return
      }
    }

    // 组合群组信息
    for (group in groupList) {
      val item = KeepassAUtil.instance.convertPwGroup2Item(group)
      item.type = SearchAdapter.ITEM_TYPE_GROUP
      listData.add(item)
    }

    // 组合条目信息
    for (entry in entryList) {
      val item = KeepassAUtil.instance.convertPwEntry2Item(entry)
      item.type = SearchAdapter.ITEM_TYPE_ENTRY
      listData.add(item)
    }

    // 组合设置项信息
    if (includeSettings) {
      for (hit in SettingSearchIndex.search(BaseApp.APP, query)) {
        val item = SimpleItemEntity()
        item.title = BaseApp.APP.getString(hit.titleRes)
        item.type = SearchAdapter.ITEM_TYPE_SETTING
        item.obj = hit
        listData.add(item)
      }
    }

    viewModelScope.launch {
      searchDataFlow.emit(listData)
    }
  }

  /**
   * 搜索群组
   */
  private fun searchGroup(
    query: String,
    listStorage: ArrayList<PwGroup>
  ) {
    for ((_, group) in BaseApp.KDB!!.pm.groups) {
      if (group == BaseApp.KDB!!.pm.recycleBin) {
        continue
      }
      if (group.name.contains(query, true)) {
        listStorage.add(group)
      }
    }
  }

  /**
   * 获取搜索记录
   */
  fun getSearchRecord() {
    listData.clear()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        val dao = BaseApp.appDatabase.searchRecordDao()
        val temp = dao.getSearchRecord()
        for (record in temp) {
          listData.add(convertRecord2Item(record))
        }
      }
      searchDataFlow.emit(listData)
    }
  }

  /**
   * 转换记录为列表实体
   */
  private fun convertRecord2Item(record: SearchRecord): SimpleItemEntity {
    val item = SimpleItemEntity()
    item.time = record.time
    item.title = record.title
    item.type = SearchAdapter.ITEM_TYPE_RECORD
    return item
  }

  /**
   * 保存搜索数据
   * @param title 搜索的数据
   */
  fun saveSearchRecord(title: String) {
    KpaUtil.scope.launch(Dispatchers.IO) {
      val dao = BaseApp.appDatabase.searchRecordDao()
      var record = dao.getRecord(title)
      if (record != null) {
        record.time = System.currentTimeMillis()
        dao.updateRecord(record)
        return@launch
      }
      record = SearchRecord()
      record.title = title
      record.time = System.currentTimeMillis()
      dao.saveRecord(record)
    }
  }

  /**
   * 删除搜索历史
   */
  fun delHistoryRecord(title: String, callback: (Boolean) -> Unit) {
    viewModelScope.launch {
      val b = withContext(Dispatchers.IO) {
        val dao = BaseApp.appDatabase.searchRecordDao()
        val record = dao.getRecord(title)
        if (record != null) {
          dao.delRecord(record)
        }
        true
      }
      callback.invoke(b)
    }
  }
}