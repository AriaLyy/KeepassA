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
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseBottomSheetDialogFragment
import com.lyy.keepassa.databinding.DialogThemePickerBinding
import com.lyy.keepassa.util.ThemeUtil

/**
 * 主题选择弹层（设置 → UI 设置 → 主题）。
 */
@Route(path = "/dialog/themePicker")
class ThemePickerDialog : BaseBottomSheetDialogFragment<DialogThemePickerBinding>() {

  override fun setLayoutId(): Int {
    return R.layout.dialog_theme_picker
  }

  override fun init(savedInstanceState: Bundle?) {
    super.init(savedInstanceState)
    BottomSheetBehavior.from(binding.llContent).state =
      BottomSheetBehavior.STATE_EXPANDED
    val appCtx: Context = requireContext().applicationContext
    val data = ArrayList(ThemeUtil.themes)
    val adapter = ThemePickerAdapter(requireContext(), data)
    binding.rvList.layoutManager = GridLayoutManager(requireContext(), 2)
    binding.rvList.hasFixedSize()
    binding.rvList.adapter = adapter

    RvItemClickSupport.addTo(binding.rvList)
      .setOnItemClickListener { _, position, _ ->
        val spec = data[position]
        val changed = spec != ThemeUtil.current(appCtx)
        if (changed) {
          ThemeUtil.saveTheme(appCtx, spec)
        }
        dismissAllowingStateLoss()
        // 换主题要重刷在栈的所有页面，等弹层拆完再 recreate，避免对话框随旧主题重建
        if (changed) {
          BaseApp.handler.post { ThemeUtil.reloadActivities() }
        }
      }
  }
}
