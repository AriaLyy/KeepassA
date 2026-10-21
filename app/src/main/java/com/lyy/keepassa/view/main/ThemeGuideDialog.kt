/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.main

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.adapter.RvItemClickSupport
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseDialog
import com.lyy.keepassa.databinding.DialogThemeGuideBinding
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.util.ThemeUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 主题切换功能引导（首页弹窗链里的一次性引导）。
 * 卡片可直接点，点一下就切过去——引导页最好的收尾是让用户真的换一次。
 */
class ThemeGuideDialog : BaseDialog<DialogThemeGuideBinding>() {

  private val closeCountDownSec = 5

  override fun setLayoutId(): Int {
    return R.layout.dialog_theme_guide
  }

  override fun initData() {
    super.initData()
    binding.titleLayout.tvTitle.text = getString(R.string.theme_guide_title)

    val data = ArrayList(ThemeUtil.themes)
    binding.rvThemes.layoutManager =
      LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
    binding.rvThemes.adapter = ThemeGuideAdapter(requireContext(), data)

    RvItemClickSupport.addTo(binding.rvThemes)
      .setOnItemClickListener { _, position, _ ->
        val spec = data[position]
        val ctx = requireContext().applicationContext
        if (spec != ThemeUtil.current(ctx)) {
          ThemeUtil.saveTheme(ctx, spec)
          dismiss()
          // 等弹层拆完再重建，否则对话框会随旧主题一起被 recreate 一遍
          BaseApp.handler.post { ThemeUtil.reloadActivities() }
        } else {
          dismiss()
        }
      }

    binding.cancel.setOnClickListener { dismiss() }
    binding.enter.setOnClickListener {
      dismiss()
      Routerfit.create(DialogRouter::class.java).showThemePickerDialog()
    }

    startCloseCountDown()
  }

  /**
   * 「关闭」倒计时：数完才允许退出，免得引导刚弹出就被顺手划掉。
   * 期间连点外部/返回键也不给关（和 MsgDialog 的 showCountDownTimer 同一意图），
   * 但主题卡片和「全部主题」立刻可点——那才是我们想让用户做的动作。
   */
  @SuppressLint("SetTextI18n")
  private fun startCloseCountDown() {
    val closeText = getString(R.string.close)
    binding.cancel.isEnabled = false
    binding.cancel.setTextColor(
      ContextCompat.getColor(requireContext(), R.color.text_gray_color)
    )
    binding.cancel.setBackgroundColor(Color.TRANSPARENT)
    dialog?.apply {
      setCancelable(false)
      setCanceledOnTouchOutside(false)
    }
    lifecycleScope.launch(Dispatchers.Main) {
      for (i in closeCountDownSec downTo 1) {
        binding.cancel.text = "$closeText ${i}s"
        delay(1000)
      }
      binding.cancel.text = closeText
      binding.cancel.isEnabled = true
      binding.cancel.setTextColor(ThemeUtil.brand(requireContext()))
      binding.cancel.setBackgroundResource(R.drawable.bg_ripple_white_selector)
      dialog?.apply {
        setCancelable(true)
        setCanceledOnTouchOutside(true)
      }
    }
  }

  override fun onStart() {
    super.onStart()
    dialog?.window?.setLayout(
      resources.getDimensionPixelSize(R.dimen.dialog_min_width),
      android.view.ViewGroup.LayoutParams.WRAP_CONTENT
    )
  }
}
