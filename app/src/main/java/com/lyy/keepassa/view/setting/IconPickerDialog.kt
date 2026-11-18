/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.setting

import android.content.Context
import android.os.Bundle
import androidx.recyclerview.widget.GridLayoutManager
import com.alibaba.android.arouter.facade.annotation.Route
import com.arialyy.frame.util.adapter.RvItemClickSupport
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseBottomSheetDialogFragment
import com.lyy.keepassa.databinding.DialogIconPickerBinding
import com.lyy.keepassa.event.LauncherIconEvent
import com.lyy.keepassa.util.LauncherIconManager
import org.greenrobot.eventbus.EventBus

/**
 * 图标选择弹层（设置 → UI 设置 → 应用图标）。图标与主题解耦，独立选择。
 */
@Route(path = "/dialog/iconPicker")
class IconPickerDialog : BaseBottomSheetDialogFragment<DialogIconPickerBinding>() {

  override fun setLayoutId(): Int {
    return R.layout.dialog_icon_picker
  }

  override fun init(savedInstanceState: Bundle?) {
    super.init(savedInstanceState)
    BottomSheetBehavior.from(binding.llContent).state =
      BottomSheetBehavior.STATE_EXPANDED
    val appCtx: Context = requireContext().applicationContext
    val data = ArrayList(LauncherIconManager.icons)
    val adapter = IconPickerAdapter(requireContext(), data)
    binding.rvList.layoutManager = GridLayoutManager(requireContext(), 2)
    binding.rvList.hasFixedSize()
    binding.rvList.adapter = adapter

    RvItemClickSupport.addTo(binding.rvList)
      .setOnItemClickListener { _, position, _ ->
        val icon = data[position]
        if (icon != LauncherIconManager.currentIcon(appCtx)) {
          LauncherIconManager.saveIcon(appCtx, icon)
          EventBus.getDefault().post(LauncherIconEvent())
        }
        dismissAllowingStateLoss()
      }
  }
}
