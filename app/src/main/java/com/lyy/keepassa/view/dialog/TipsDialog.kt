/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.dialog

import android.text.SpannableStringBuilder
import com.alibaba.android.arouter.facade.annotation.Route
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.SpanUtils
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseDialog
import com.lyy.keepassa.base.KeyConstance
import com.lyy.keepassa.databinding.DialogTipBinding
import com.lyy.keepassa.util.CommonKVStorage
import com.lyy.keepassa.util.doClick

/**
 * 每日提示弹窗：内容由 [DailyTips] 目录驱动，每天轮换一条，
 * 也可以点“换一条”手动翻看其余提示。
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
    val vector = ResUtil.getSvgIcon(R.drawable.ic_lightbulb_on, R.color.colorPrimary)
    binding.msgTitle = ResUtil.getString(R.string.title_tip_of_day)
    binding.includeLayout.tvTitle.setLeftIcon(vector!!)
    binding.cancel.doClick {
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

  private fun showTip(index: Int): SpannableStringBuilder {
    tipIndex = index
    CommonKVStorage.put(KeyConstance.KEY_TIP_INDEX, index)
    val tip = DailyTips.all[index]
    val context = binding.tvContent.context
    val span = SpanUtils.with(binding.tvContent)
      .append(context.getString(tip.titleRes) + "\n")
      .setBold()
      .setFontSize(16, true)
      .append(context.getString(tip.stepsRes))
      .setFontSize(14, true)
    tip.images.forEach { img ->
      span.appendImage(img)
    }
    return span.create()
  }
}
