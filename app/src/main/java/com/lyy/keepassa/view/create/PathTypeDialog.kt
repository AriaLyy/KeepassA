/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.create

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.arialyy.frame.util.adapter.AbsHolder
import com.arialyy.frame.util.adapter.AbsRVAdapter
import com.arialyy.frame.util.adapter.RvItemClickSupport
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseBottomSheetDialogFragment
import com.lyy.keepassa.databinding.DialogPathTypeBinding
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.view.StorageType.AFS
import com.lyy.keepassa.view.StorageType.DROPBOX
import com.lyy.keepassa.view.StorageType.ONE_DRIVE
import com.lyy.keepassa.view.StorageType.WEBDAV
import com.lyy.keepassa.view.launcher.LauncherModule

/**
 * 数据库路径选择
 * @param dbName 如果是webdav，该字段为文件的http url
 */
class PathTypeDialog(
  private val dbName: String
) : BaseBottomSheetDialogFragment<DialogPathTypeBinding>(), View.OnClickListener {

  private lateinit var module: CreateDbModule

  override fun setLayoutId(): Int {
    return R.layout.dialog_path_type
  }

  override fun init(savedInstanceState: Bundle?) {
    super.init(savedInstanceState)
    module = ViewModelProvider(requireActivity())
        .get(CreateDbModule::class.java)

    val data: ArrayList<SimpleItemEntity> = ArrayList()
    val adapter = SourceAdapter(requireContext(), data)
    binding.list.layoutManager = LinearLayoutManager(requireContext(), RecyclerView.VERTICAL, false)
    binding.list.adapter = adapter
    binding.content.post {
      module.getDbOpenTypeData(requireContext())
          .observe(this, Observer { items ->
            // 历史记录在主页已有独立入口，来源选择里没有对应处理分支，这里不展示
            data.addAll(items.filter { it.id != LauncherModule.HISTORY_ID })
            adapter.notifyDataSetChanged()
          })
    }
    mRootView.setOnClickListener(this)
    binding.close.setOnClickListener(this)
    RvItemClickSupport.addTo(binding.list)
        .setOnItemClickListener { _, position, _ ->
          when (data[position].id) {
            AFS.type -> {
              module.storageType = AFS
            }
            DROPBOX.type -> {
              module.storageType = DROPBOX
            }
            WEBDAV.type -> {
              module.storageType = WEBDAV
            }
            ONE_DRIVE.type -> {
              module.storageType = ONE_DRIVE
            }
          }
          dismiss()
        }

  }

  override fun onClick(v: View?) {
    when (v!!.id) {
      mRootView.id, R.id.close -> dismiss()
    }
  }

  /**
   * 来源行适配器：40dp chip 图标 + 标题
   */
  private class SourceAdapter(
    context: Context,
    data: List<SimpleItemEntity>
  ) : AbsRVAdapter<SimpleItemEntity, SourceAdapter.Holder>(context, data) {

    override fun getViewHolder(
      convertView: View?,
      viewType: Int
    ): Holder {
      return Holder(convertView!!)
    }

    override fun setLayoutId(type: Int): Int {
      return R.layout.item_path_type
    }

    override fun bindData(
      holder: Holder?,
      position: Int,
      item: SimpleItemEntity?
    ) {
      holder!!.icon.setImageResource(item!!.icon)
      holder.title.text = item.title
    }

    class Holder(view: View) : AbsHolder(view) {
      val icon: AppCompatImageView = view.findViewById(R.id.icon)
      val title: TextView = view.findViewById(R.id.title)
    }
  }
}
