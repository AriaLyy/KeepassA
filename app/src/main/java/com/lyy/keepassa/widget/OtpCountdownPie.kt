/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.lyy.keepassa.R
import kotlin.math.min
import com.lyy.keepassa.util.ThemeUtil

/**
 * TOTP 剩余时间饼图。
 *
 * 按 Unix 时间取相位而不是从绑定时刻起算：同一屏的条目令牌窗口是同一个，
 * 从绑定时刻起算会让各行指向不同的剩余时间。
 */
class OtpCountdownPie @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

  private val arcColor = ThemeUtil.color(context, R.attr.kpaOtpArc, R.color.theme_elk_otp_arc)
  private val trackColor = ThemeUtil.color(context, R.attr.kpaOtpTrack, R.color.theme_elk_otp_track)
  private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
  }

  private val ticker = object : Runnable {
    override fun run() {
      if (isShown) {
        invalidate()
      }
      postDelayed(this, 1000L - System.currentTimeMillis() % 1000L)
    }
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    post(ticker)
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    removeCallbacks(ticker)
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    // RFC 6238 默认窗口；库里 5 种 compose 格式取 period 要各走一遍解析，
    // 列表只用它示意剩余时间，不值得为此把非 30s 的分支全接上
    val period = 30L
    val remaining = period - System.currentTimeMillis() / 1000L % period
    val remainAngle = 360f * remaining / period

    val size = min(width, height).toFloat()
    val half = size / 2f
    // 先铺整圆再叠剩余扇形：两块扇形相邻着画会在接缝处漏出发丝状白线
    fillPaint.color = trackColor
    canvas.drawCircle(half, half, half, fillPaint)
    fillPaint.color = arcColor
    canvas.drawArc(0f, 0f, size, size, -90f, remainAngle, true, fillPaint)
  }
}
