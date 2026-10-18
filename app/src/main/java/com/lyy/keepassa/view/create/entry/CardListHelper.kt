/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.create.entry

import android.animation.ObjectAnimator
import android.graphics.drawable.GradientDrawable
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.animation.doOnEnd
import androidx.recyclerview.widget.LinearLayoutManager
import com.lyy.keepassa.databinding.LayoutEntryCreateStrCardBinding
import com.lyy.keepassa.util.doClick
import com.lyy.keepassa.widget.toPx

/**
 * 自定义字段/附件卡是裸 ConstraintLayout，玻璃化后由代码涂底色：
 * 与 MaterialCardView 卡片同配方（12dp 圆角 + 同色描边）
 */
internal fun View.setGlassCardTint(
  fillColor: Int,
  strokeColor: Int,
  strokeWidthPx: Int
) {
  background = GradientDrawable().apply {
    shape = GradientDrawable.RECTANGLE
    cornerRadius = 12.toPx().toFloat()
    setColor(fillColor)
    setStroke(strokeWidthPx, strokeColor)
  }
}

/**
 * @Author laoyuyu
 * @Description
 * @Date 3:27 PM 2023/10/25
 **/
internal class CardListHelper(val binding: LayoutEntryCreateStrCardBinding) {

  companion object {
    private val ARROW_ANIM_DURATION = 100L
  }

  private var isExpand = false

  fun handleList() {
    binding.rvList.apply {
      setHasFixedSize(true)
      layoutManager = object : LinearLayoutManager(context) {
        override fun canScrollVertically(): Boolean {
          return false
        }
      }
      isNestedScrollingEnabled = false
    }
    handleArrow()
  }

  private fun handleArrow() {
    binding.vClick.doClick {
      if (!isExpand) {
        expand()
        return@doClick
      }
      hind()
    }
  }

  private fun hind() {
    val anim = ObjectAnimator.ofFloat(binding.ivArrow, "rotation", 180f, 0f)
    anim.duration = ARROW_ANIM_DURATION
    anim.doOnEnd {
      isExpand = false
      binding.rvList.visibility = ConstraintLayout.GONE
    }
    anim.start()
  }

  /**
   * 展开列表
   */
  private fun expand() {
    val anim = ObjectAnimator.ofFloat(binding.ivArrow, "rotation", 0f, 180f)
    anim.duration = ARROW_ANIM_DURATION
    anim.doOnEnd {
      isExpand = true
      binding.rvList.visibility = ConstraintLayout.VISIBLE
    }
    anim.start()
  }
}