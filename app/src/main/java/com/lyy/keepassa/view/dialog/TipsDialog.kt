/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.dialog

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import com.alibaba.android.arouter.facade.annotation.Route
import com.arialyy.frame.router.Routerfit
import com.blankj.utilcode.util.SizeUtils
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseDialog
import com.lyy.keepassa.base.KeyConstance
import com.lyy.keepassa.databinding.DialogTipBinding
import com.lyy.keepassa.databinding.ViewTipStepBinding
import com.lyy.keepassa.router.ActivityRouter
import com.lyy.keepassa.util.CommonKVStorage
import com.lyy.keepassa.util.ThemeUtil
import com.lyy.keepassa.util.doClick
import com.lyy.keepassa.view.setting.CredentialManagerSettingsShortcut

/**
 * 每日提示弹窗：内容由 [DailyTips] 目录驱动，每天轮换一条，
 * 也可以点「换一条」手动翻看其余提示；点「去设置」直达该提示对应的设置项并滚动高亮。
 * 使用普通 Dialog 窗口手动沉底，避免 BottomSheetDialog 对系统栏的 edge-to-edge 干预。
 *
 * @Author laoyuyu
 * @Description
 * @Date 4:05 PM 2023/5/10
 **/
@Route(path = "/dialog/tipsDialog")
class TipsDialog : BaseDialog<DialogTipBinding>() {
  private var tipIndex = 0

  override fun setLayoutId(): Int {
    return R.layout.dialog_tip
  }

  override fun initData() {
    super.initData()
    setupBottomWindow()
    binding.cancel.doClick {
      dismiss()
    }
    binding.close.doClick {
      dismiss()
    }
    binding.next.doClick {
      showTip(DailyTips.nextIndex(tipIndex))
    }

    binding.cbShow.isChecked = CommonKVStorage.getBoolean(KeyConstance.KEY_DONT_SHOW_TIP, false)

    binding.cbShow.setOnCheckedChangeListener { _, isChecked ->
      CommonKVStorage.put(KeyConstance.KEY_DONT_SHOW_TIP, isChecked)
    }

    // 每日链路和手动翻看共用同一个轮换进度，翻过的提示下次自动跳过
    showTip(DailyTips.nextIndex(CommonKVStorage.getInt(KeyConstance.KEY_TIP_INDEX, -1)))
  }

  /**
   * 窗口沉底：宽度撑满、贴底部、进出场用现成的 dialog_y_enter/exit 滑动动画
   */
  private fun setupBottomWindow() {
    dialog?.window?.apply {
      setGravity(Gravity.BOTTOM)
      attributes = attributes.apply {
        width = WindowManager.LayoutParams.MATCH_PARENT
        height = WindowManager.LayoutParams.WRAP_CONTENT
        windowAnimations = R.style.TipSheetDialogAnim
      }
      setBackgroundDrawableResource(android.R.color.transparent)
    }
  }

  private fun showTip(index: Int) {
    tipIndex = index
    CommonKVStorage.put(KeyConstance.KEY_TIP_INDEX, index)
    val tip = DailyTips.all[index]
    val context = binding.tvTitle.context

    binding.ivIcon.setImageResource(tip.iconRes)
    binding.tvTitle.text = context.getString(tip.titleRes)
    val raw = context.getString(tip.stepsRes)
    val newline = raw.indexOf('\n')
    val pathLine = if (newline >= 0) raw.substring(0, newline) else raw
    val desc = if (newline >= 0) raw.substring(newline + 1).trim() else ""
    binding.tvDesc.text = desc
    binding.tvDesc.visibility = if (desc.isEmpty()) View.GONE else View.VISIBLE
    binding.tvProgress.text =
      context.getString(R.string.tip_head_progress, index + 1, DailyTips.all.size)

    renderTimeline(pathLine, desc)
    renderDots()
    handleJump(tip)
  }

  /**
   * stepsRes 的首行是「设置 → 用户界面设置 → 深色模式」样式的路径，
   * 渲染为一张张玻璃卡步骤行；说明文字已提到标题下方做 summary。
   */
  private fun renderTimeline(pathLine: String, desc: String) {
    binding.timeline.removeAllViews()
    val context = binding.timeline.context
    val steps = pathLine.split("→")
      .map { it.trim() }
      .filter { it.isNotEmpty() }
    if (steps.isEmpty()) return

    val brand = ThemeUtil.brand(context)

    steps.forEachIndexed { i, step ->
      val item = ViewTipStepBinding.inflate(layoutInflater, binding.timeline, false)
      item.tvStep.text = step
      val isLast = i == steps.size - 1

      val dot = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        if (isLast) {
          // 结果节点：品牌色实心
          setColor(brand)
        } else {
          // 路径节点：透底空心 + 品牌色描边
          setColor(Color.TRANSPARENT)
          setStroke(SizeUtils.dp2px(2.5f), brand)
        }
      }
      item.dot.background = dot

      if (isLast) {
        item.ivCheck.visibility = View.VISIBLE
      }
      binding.timeline.addView(item.root)
    }
  }

  private fun renderDots() {
    val context = binding.llDots.context
    val brand = ThemeUtil.brand(context)
    val off = ThemeUtil.brandShell(context)
    binding.llDots.removeAllViews()
    val size = SizeUtils.dp2px(6f)
    val margin = SizeUtils.dp2px(3f)
    repeat(DailyTips.all.size) { i ->
      val dot = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(if (i == tipIndex) brand else off)
      }
      val v = View(context).apply { background = dot }
      binding.llDots.addView(
        v,
        LinearLayout.LayoutParams(size, size).apply {
          marginStart = margin
          marginEnd = margin
        }
      )
    }
  }

  private fun handleJump(tip: DailyTip) {
    val jump = tip.jump
    val context = binding.goSetting.context
    if (jump == null) {
      binding.goSetting.visibility = View.GONE
    } else {
      binding.goSetting.visibility = View.VISIBLE
      binding.goSetting.doClick {
        Routerfit.create(ActivityRouter::class.java).toAppSetting(
          type = jump.settingType,
          scrollKey = jump.scrollKeyRes?.let { context.getString(it) }
        )
        dismiss()
      }
    }
    // 凭据提供方还要去系统设置选首选服务，额外给个系统直达入口
    val showSystem = jump != null && Build.VERSION.SDK_INT >= 34 &&
      jump.scrollKeyRes == R.string.set_key_credential_provider_switch
    binding.goSystem.visibility = if (showSystem) View.VISIBLE else View.GONE
    if (showSystem) {
      binding.goSystem.doClick {
        CredentialManagerSettingsShortcut.open(requireActivity())
      }
    }
  }
}
