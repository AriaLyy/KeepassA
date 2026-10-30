/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.search

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.widget.SearchView.OnQueryTextListener
import androidx.core.app.ActivityOptionsCompat
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.ResUtil
import com.keepassdroid.database.PwDataInf
import com.lyy.keepassa.R
import com.lyy.keepassa.R.color
import com.lyy.keepassa.base.BaseDialog
import com.lyy.keepassa.databinding.DialogSearchBinding
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.router.ActivityRouter
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.doOnItemClickListener
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 搜索
 */
class SearchDialog : BaseDialog<DialogSearchBinding>() {

  private lateinit var module: SearchModule
  private lateinit var adapter: SearchAdapter
  private val listData = mutableListOf<SimpleItemEntity>()

  init {
    setStyle(DialogFragment.STYLE_NORMAL, R.style.FullScreenDialog)
  }

  override fun setLayoutId(): Int {
    return R.layout.dialog_search
  }

  override fun onCreateView(
    inflater: LayoutInflater,
    container: ViewGroup?,
    savedInstanceState: Bundle?
  ): View? {
    dialog!!.window!!.setBackgroundDrawable(ColorDrawable(ResUtil.getColor(color.mask)))
    return super.onCreateView(inflater, container, savedInstanceState)
  }

  override fun initData() {
    super.initData()
    module = ViewModelProvider(requireActivity()).get(SearchModule::class.java)
    binding.bg.setOnClickListener {
      dismiss()
    }
    initList()
    initSearchWidget()
    listenerGetSearchData()
    module.getSearchRecord()
  }

  private fun initSearchWidget() {
    binding.search.requestFocusFromTouch()
    binding.search.setIconifiedByDefault(true)
    binding.search.isIconified = false
    // BaseDialogTheme 继承 Theme.AppCompat.Dialog(非 DayNight),SearchAutoComplete 的文字/hint 颜色不会跟随夜间模式,这里手动覆盖
    val searchAutoComplete = binding.search.findViewById<androidx.appcompat.widget.SearchView.SearchAutoComplete>(
      androidx.appcompat.R.id.search_src_text
    )
    searchAutoComplete.setTextColor(ResUtil.getColor(color.text_black_color))
    searchAutoComplete.setHintTextColor(ResUtil.getColor(color.text_hint_color))
    // EditText 的下划线 drawable 与 AppCompat tint 双清：任何一条路都套不回下划线
    searchAutoComplete.background = ColorDrawable(Color.TRANSPARENT)
    searchAutoComplete.supportBackgroundTintList = ColorStateList.valueOf(Color.TRANSPARENT)
    // SearchView 内部各层（plate/edit_frame）可能带主题背景，统一清空：
    // 面板上不允许任何 drawable 再画出线条
    binding.search.post {
      listOf(
        androidx.appcompat.R.id.search_plate,
        androidx.appcompat.R.id.search_edit_frame
      ).forEach { id ->
        binding.search.findViewById<View>(id)?.background = null
      }
    }
    // 清除按钮图标颜色同样需要手动覆盖
    val closeBtn = binding.search.findViewById<ImageView>(androidx.appcompat.R.id.search_close_btn)
    closeBtn.setColorFilter(ResUtil.getColor(color.text_hint_color))
    // 左上角搜索图标颜色手动覆盖
    // SearchView 内部在文字变化时会重置 search_mag_icon 的 drawable(三条横 ↔ 放大镜),需要每次重新 tint
    val tintColor = ResUtil.getColor(color.text_hint_color)
    val tintList = android.content.res.ColorStateList.valueOf(tintColor)
    fun tintSearchMagIcon() {
      binding.search.findViewById<ImageView>(androidx.appcompat.R.id.search_mag_icon).apply {
        setImageTintList(tintList)
        setColorFilter(tintColor)
      }
    }
    binding.search.post { tintSearchMagIcon() }
    binding.search.setOnQueryTextListener(object : OnQueryTextListener {
      /**
       * 当点击搜索按钮时触发该方法
       */
      override fun onQueryTextSubmit(query: String?): Boolean {
        if (!query.isNullOrBlank()) {
          adapter.queryString = query
          searchData(query)
        }

        return true
      }

      /**
       * 当搜索内容改变时触发该方法
       */
      override fun onQueryTextChange(newText: String?): Boolean {
        binding.search.post { tintSearchMagIcon() }
        if (!newText.isNullOrBlank()) {
          adapter.queryString = newText
          searchData(newText)
        }
        return true
      }
    })
  }

  @SuppressLint("NotifyDataSetChanged")
  private fun listenerGetSearchData() {
    lifecycleScope.launch {
      module.searchDataFlow.collectLatest { list ->
        listData.clear()
        if (!list.isNullOrEmpty()) {
          listData.addAll(list)
        }
        adapter.notifyDataSetChanged()
      }
    }
  }

  /**
   * 搜索数据
   */
  private fun searchData(query: String) {
    if (query.isEmpty()) {
      module.getSearchRecord()
      return
    }
    module.searchEntry(query, includeSettings = true)
  }

  /**
   * 初始化列表
   */
  private fun initList() {
    adapter = SearchAdapter(requireContext(), listData, object : DelListener {
      @SuppressLint("NotifyDataSetChanged")
      override fun onDel(v: View, position: Int) {
        val item = listData[position]
        module.delHistoryRecord(item.title.toString()) {
          listData.remove(item)
          adapter.notifyDataSetChanged()
        }
      }
    })
    binding.list.layoutManager = LinearLayoutManager(context)
    binding.list.adapter = adapter
    binding.list.doOnItemClickListener { _, position, _ ->
      val item = listData[position]
      if (item.type == SearchAdapter.ITEM_TYPE_RECORD) {
        // 处理历史记录，直接使用该历史搜索数据，输入框设置该历史记录
        binding.search.setQuery(item.title, true)
        return@doOnItemClickListener
      }
      // 设置项：直达对应设置页并高亮
      if (item.type == SearchAdapter.ITEM_TYPE_SETTING) {
        val entry = item.obj as SettingEntry
        Routerfit.create(ActivityRouter::class.java).toAppSetting(
            type = entry.type,
            opt = ActivityOptionsCompat.makeSceneTransitionAnimation(requireActivity()),
            scrollKey = getString(entry.keyRes)
        )
        dismiss()
        return@doOnItemClickListener
      }
      // 处理搜索结果
      module.saveSearchRecord(item.title.toString())
      KeepassAUtil.instance.turnEntryDetail(context as FragmentActivity, item.obj as PwDataInf)
      dismiss()
    }
  }
}