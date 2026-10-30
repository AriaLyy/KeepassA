/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.widget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateInterpolator
import androidx.core.graphics.ColorUtils
import com.lyy.keepassa.R
import com.lyy.keepassa.util.InterpolatorConstance
import com.lyy.keepassa.util.ThemeUtil

/**
 * 子按钮沿弧弹出时，在弧的位置画一段虚线轨道 + 刻度点。
 *
 * 子按钮是 FloatingActionMenu 运行时加到 android.R.id.content 上的，坐标是 content 系的绝对值；
 * 本 View 铺满 content 并按同一套坐标绘制，所以能压在列表之上、子按钮之下。
 */
class ArcTrackView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

  private val density = context.resources.displayMetrics.density
  private val brand = ThemeUtil.color(context, R.attr.kpaBrand, R.color.theme_elk_brand)

  private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.STROKE
    strokeWidth = LINE_DP * density
    color = ColorUtils.setAlphaComponent(brand, 0x59)
    pathEffect = android.graphics.DashPathEffect(
      floatArrayOf(6f * density, 5f * density), 0f
    )
  }

  private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
    style = Paint.Style.FILL
    color = ColorUtils.setAlphaComponent(brand, 0x8C)
  }

  private var cx = 0f
  private var cy = 0f
  private var radius = 0f
  private var startAngle = 180f
  private var sweepAngle = 90f
  private var progress = 0f
  private var animator: ValueAnimator? = null

  init {
    visibility = GONE
  }

  fun showAt(center: Point, radiusPx: Int, fromAngle: Float, sweep: Float) {
    cx = center.x.toFloat()
    cy = center.y.toFloat()
    radius = radiusPx.toFloat()
    startAngle = fromAngle
    sweepAngle = sweep
    visibility = VISIBLE
    animate(0f, 1f, OPEN_MS, InterpolatorConstance.spring)
  }

  fun hide() {
    if (visibility != VISIBLE) return
    animate(progress, 0f, CLOSE_MS, AccelerateInterpolator())
  }

  private fun animate(from: Float, to: Float, duration: Long, interp: android.view.animation.Interpolator) {
    animator?.cancel()
    animator = ValueAnimator.ofFloat(from, to).apply {
      this.duration = duration
      interpolator = interp
      addUpdateListener {
        progress = it.animatedValue as Float
        alpha = progress
        invalidate()
      }
      start()
    }
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    if (radius <= 0f || progress <= 0f) return
    // spring 的过冲只该用在位移上：弧长跟着过冲会画过最后一颗按钮，多出半截虚线
    val sweep = sweepAngle * progress.coerceIn(0f, 1f)
    val left = cx - radius
    val top = cy - radius
    val right = cx + radius
    val bottom = cy + radius
    canvas.drawArc(left, top, right, bottom, startAngle, sweep, false, linePaint)

    // 刻度点：把整段弧等分成若干份，逐点落在弧上
    val arcLen = radius * Math.toRadians(sweep.toDouble())
    val count = (arcLen / (TICK_STEP_DP * density)).toInt()
    if (count < 2) return
    val dot = TICK_DP * density / 2f
    for (i in 0..count) {
      val a = Math.toRadians((startAngle + sweep * i / count).toDouble())
      canvas.drawCircle(
        (cx + radius * Math.cos(a)).toFloat(),
        (cy + radius * Math.sin(a)).toFloat(),
        dot, tickPaint
      )
    }
  }

  companion object {
    private const val LINE_DP = 1.5f
    private const val TICK_DP = 2.5f
    private const val TICK_STEP_DP = 14f
    private const val OPEN_MS = 320L
    private const val CLOSE_MS = 180L
  }
}
