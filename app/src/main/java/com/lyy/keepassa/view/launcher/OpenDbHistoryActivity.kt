/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.launcher

import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.arialyy.frame.util.adapter.AbsHolder
import com.arialyy.frame.util.adapter.AbsRVAdapter
import com.gyf.immersionbar.ImmersionBar
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.databinding.ActivityOpenDbHistoryBinding
import com.lyy.keepassa.entity.DbHistoryRecord
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.event.ChangeDbEvent
import com.lyy.keepassa.event.DbHistoryEvent
import com.lyy.keepassa.util.doOnInterceptTouchEvent
import com.lyy.keepassa.util.doOnItemClickListener
import com.lyy.keepassa.util.doOnItemLongClickListener
import com.lyy.keepassa.view.StorageType
import org.greenrobot.eventbus.EventBus
import timber.log.Timber
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.lyy.keepassa.util.ThemeUtil

/**
 * 数据库打开记录列表
 */
class OpenDbHistoryActivity : BaseActivity<ActivityOpenDbHistoryBinding>() {

  private val data: ArrayList<SimpleItemEntity> = ArrayList()
  private lateinit var adapter: DbHistoryAdapter
  private lateinit var module: OpenDbHistoryModule
  private var curx = 0

  override fun setLayoutId(): Int {
    return R.layout.activity_open_db_history
  }

  override fun handleStatusBar() {
    // 插画贯通到顶：状态栏透明，与 LauncherActivity 同配方
    ImmersionBar.with(this)
      .transparentStatusBar()
      .transparentNavigationBar()
      .autoDarkModeEnable(true)
      .autoStatusBarDarkModeEnable(true, 0.2f)
      .flymeOSStatusBarFontColor(R.color.text_black_color)
      .autoNavigationBarDarkModeEnable(true, 0.2f)
      .statusBarDarkFont(true, 0.2f)
      .init()
  }

  /**
   * layout_action_bar 原样 include，仅运行时把底色/阴影去掉、文字图标反白，
   * 适配插画贯通的透明标题栏
   */
  private fun transparentToolbar() {
    toolbar.elevation = 0f
    toolbar.setBackgroundColor(Color.TRANSPARENT)
    val onBg = ThemeUtil.color(this, R.attr.kpaOnLauncherBg, R.color.theme_elk_on_launcher_bg)
    toolbar.setTitleTextColor(onBg)
    toolbar.setSubtitleTextColor(
      ThemeUtil.color(this, R.attr.kpaOnLauncherBgSecondary, R.color.theme_elk_on_launcher_bg_secondary)
    )
    toolbar.navigationIcon?.mutate()?.setTint(onBg)
  }

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    module = ViewModelProvider(this)[OpenDbHistoryModule::class.java]
    toolbar.title = getString(R.string.history_record)
    toolbar.subtitle = getString(R.string.history_subtitle)
    transparentToolbar()
    adapter = DbHistoryAdapter(this, data)
    binding.list.layoutManager = LinearLayoutManager(this)
    binding.list.setHasFixedSize(true)
    binding.list.adapter = adapter

    module.getDbOpenRecordList(this)
      .observe(this, Observer { list ->
        // liveData 在页面每次回到前台都会重跑，先清再灌，别把记录灌成双份
        data.clear()
        if (!list.isNullOrEmpty()) {
          data.addAll(list)
        }
        adapter.notifyDataSetChanged()
        binding.temp.visibility = if (data.isEmpty()) View.VISIBLE else View.GONE
      })

    binding.list.doOnItemClickListener { _, position, _ ->
      val record = data[position].obj as DbHistoryRecord
      finishAfterTransition()
      val event = ChangeDbEvent(
        dbName = record.dbName,
        localFileUri = record.localDbUri.toUri(),
        cloudPath = record.cloudDiskPath,
        uriType = StorageType.valueOf(record.type),
        keyUri = if (TextUtils.isEmpty(record.keyUri)) null else record.keyUri.toUri()
      )
      lifecycleScope.launch {
        checkQuickRecord(event.localFileUri.toString())
        EventBus.getDefault().post(event)
      }
    }

    binding.list.doOnItemLongClickListener { _, position, v ->
      showDelPopMenu(position, v)
      return@doOnItemLongClickListener true
    }

    // 获取点击位置
    binding.list.doOnInterceptTouchEvent { _, e ->
      if (e.action == MotionEvent.ACTION_DOWN) {
        curx = e.x.toInt()
      }
      return@doOnInterceptTouchEvent false
    }
  }

  private suspend fun checkQuickRecord(localUri: String){
    // 检查快速解锁，如果对应的本地文件名有对应的快速解锁记录，删除该记录
    val unlockDao = BaseApp.appDatabase.quickUnlockDao()
    val unLockRecord = unlockDao.findRecord(localUri)
    if (unLockRecord != null){
      Timber.d("记录存在，删除记录：${localUri}")
      unlockDao.deleteRecord(unLockRecord)
    }
  }

  private fun showDelPopMenu(
    position: Int,
    v: View
  ) {
    val popM = DelHistoryPopMenu(this, v, curx)
    popM.getPopMenu()
      .setOnMenuItemClickListener {
        val item = data[position]
        module.deleteHistoryRecord(item)
        data.removeAt(position)
        adapter.notifyItemRemoved(position)
        if (data.isEmpty()) {
          binding.temp.visibility = View.VISIBLE
          EventBus.getDefault().post(DbHistoryEvent(true))
        }
        return@setOnMenuItemClickListener true
      }
    popM.show()
  }

  override fun onDestroy() {
    super.onDestroy()
  }

  /**
   * 历史记录玻璃卡适配器，数据仍复用 [SimpleItemEntity]（icon/标题/时间）
   */
  private class DbHistoryAdapter(
    context: Context,
    data: List<SimpleItemEntity>
  ) : AbsRVAdapter<SimpleItemEntity, DbHistoryAdapter.Holder>(context, data) {

    override fun getViewHolder(
      convertView: View?,
      viewType: Int
    ): Holder {
      return Holder(convertView!!)
    }

    override fun setLayoutId(type: Int): Int {
      return R.layout.item_db_history
    }

    override fun bindData(
      holder: Holder?,
      position: Int,
      item: SimpleItemEntity?
    ) {
      holder!!.icon.setImageResource(item!!.icon)
      holder.title.text = item.title
      holder.des.text = item.subTitle
    }

    class Holder(view: View) : AbsHolder(view) {
      val icon: AppCompatImageView = view.findViewById(R.id.icon)
      val title: TextView = view.findViewById(R.id.title)
      val des: TextView = view.findViewById(R.id.des)
    }
  }
}