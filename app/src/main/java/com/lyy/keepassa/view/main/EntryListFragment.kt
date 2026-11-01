/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.main

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.MotionEvent
import android.view.View
import androidx.appcompat.widget.AppCompatImageView
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.alibaba.android.arouter.facade.annotation.Autowired
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.arialyy.frame.util.ResUtil
import com.arialyy.frame.util.adapter.RvItemClickSupport
import com.keepassdroid.database.PwEntry
import com.keepassdroid.utils.Types
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseFragment
import com.lyy.keepassa.databinding.FragmentEntryRecordBinding
import com.lyy.keepassa.entity.EntryRecord
import com.lyy.keepassa.entity.showPopMenu
import com.lyy.keepassa.event.EntryState.DELETE
import com.lyy.keepassa.event.EntryState.MODIFY
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.doOnInterceptTouchEvent
import com.lyy.keepassa.util.updateModifyEntry
import com.lyy.keepassa.view.SimpleEntryAdapter
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import com.lyy.keepassa.util.ThemeUtil

@Route(path = "/main/fragment/entry")
class EntryListFragment : BaseFragment<FragmentEntryRecordBinding>() {

  companion object {
    const val TYPE_HISTORY = "TYPE_HISTORY"
    const val TYPE_TOTP = "TYPE_TOTP"
  }

  private lateinit var module: EntryListModule
  private lateinit var adapter: SimpleEntryAdapter
  private var curx = 0

  @Autowired(name = "type")
  @JvmField
  var type = TYPE_HISTORY

  override fun onAttach(context: Context) {
    super.onAttach(context)
    module = ViewModelProvider(this)[EntryListModule::class.java]
  }

  override fun initData() {
    ARouter.getInstance().inject(this)
    adapter = SimpleEntryAdapter(
      requireContext(), module.entryData, R.layout.item_entry_home
    )
    binding.list.setHasFixedSize(true)
    binding.list.layoutManager = LinearLayoutManager(context)
    binding.list.adapter = adapter
    // 间隙走 item_entry_home 自身 marginTop，理由同 HomeFragment

    RvItemClickSupport.addTo(binding.list)
      .setOnItemClickListener { _, position, v ->
        if (position < 0 || position >= module.entryData.size) {
          return@setOnItemClickListener
        }
        val item = module.entryData[position]
        val icon = v.findViewById<AppCompatImageView>(R.id.icon)
        KeepassAUtil.instance.turnEntryDetail(requireActivity(), item.obj as PwEntry, icon)
      }

    // 长按处理
    RvItemClickSupport.addTo(binding.list)
      .setOnItemLongClickListener { _, position, v ->
        // 列表清空/刷新后长按可能带 NO_POSITION(-1) 命中（Crashlytics 778813b6）
        if (position < 0 || position >= module.entryData.size) {
          return@setOnItemLongClickListener false
        }
        module.entryData[position].showPopMenu(requireActivity(), v, curx)
        true
      }

    // 获取点击位置
    binding.list.doOnInterceptTouchEvent { _, e ->
      if (e.action == MotionEvent.ACTION_DOWN) {
        curx = e.x.toInt()
      }
      return@doOnInterceptTouchEvent false
    }
    if (type == TYPE_TOTP) {
      binding.temp.setText(ResUtil.getString(R.string.no_totp_token))
    }
    initRefresh()
    listenerGetData()
    listenerEntryStateChange()
    listenerUpdateRecord()
    setData()
  }

  @SuppressLint("NotifyDataSetChanged")
  private fun listenerGetData() {
    lifecycleScope.launch {
      module.getDataFlow.collectLatest { list ->
        if (list.isNullOrEmpty()) {
          binding.temp.visibility = View.VISIBLE
          binding.swipe.isRefreshing = false
          return@collectLatest
        }
        module.entryData.sortByDescending { it.time }
        binding.temp.visibility = View.GONE
        binding.swipe.isRefreshing = false
        adapter.notifyDataSetChanged()
      }
    }
  }

  /**
   * listener the entry status change, there are states: create, delete, modify, move
   */
  private fun listenerEntryStateChange() {
    lifecycleScope.launch {
      KpaUtil.kdbHandlerService.entryStateChangeFlow.collectLatest {
        if (it.pwEntryV4 == null) {
          return@collectLatest
        }
        if (it.state == MODIFY) {
          adapter.updateModifyEntry(module.entryData, it.pwEntryV4, it.oldParent!!)
          return@collectLatest
        }
        if (it.state == DELETE) {
          module.deleteEntry(adapter, it.pwEntryV4, it.oldParent!!, type)
          return@collectLatest
        }
      }
    }
  }

  private fun initRefresh() {
    binding.swipe.setColorSchemeColors(*ThemeUtil.getGlassBgColors(requireContext()).toIntArray())
    binding.swipe.setOnRefreshListener {
      setData()
    }
  }

  private fun setData() {
    module.getData(type)
  }

  private fun listenerUpdateRecord() {
    lifecycleScope.launch {
      KpaUtil.openEntryRecordFlow.collectLatest {
        onAddOrUpdateRecord(it)
      }
    }
  }

  private fun onAddOrUpdateRecord(record: EntryRecord) {
    if (type == TYPE_TOTP) {
      Timber.d("Currently is totp module, ignore this event")
      return
    }
    if (binding.temp.visibility == View.VISIBLE) {
      binding.temp.visibility = View.GONE
    }
    val newRecordUUid = Types.bytestoUUID(record.uuid)
    // 查找是该记录是否存在
    val oldRecord = module.entryData.find { (it.obj as PwEntry).uuid == newRecordUUid }

    val entry = BaseApp.KDB.pm.entries[newRecordUUid]
    entry?.let { it ->
      if (oldRecord == null) {
        val itemData = KeepassAUtil.instance.convertPwEntry2Item(it)
        itemData.time = record.time
        module.entryData.add(itemData)
        adapter.notifyItemInserted(module.entryData.size - 1)
        return@let
      }
      val itemData = KeepassAUtil.instance.convertPwEntry2Item(it)
      oldRecord.title = record.title
      oldRecord.subTitle = itemData.subTitle
      oldRecord.time = record.time

      val index = module.entryData.indexOfFirst { oldRecord.id == it.id }

      if (index in module.entryData.indices) {
        adapter.notifyItemChanged(index)
        return@let
      }
      adapter.notifyDataSetChanged()
    }
  }

  override fun setLayoutId(): Int {
    return R.layout.fragment_entry_record
  }
}