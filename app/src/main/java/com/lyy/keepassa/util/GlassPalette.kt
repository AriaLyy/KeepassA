/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import com.arialyy.frame.util.ResUtil
import com.lyy.keepassa.R
import com.lyy.keepassa.widget.toPx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.min
import com.lyy.keepassa.util.ThemeUtil
import com.lyy.keepassa.base.BaseApp

/**
 * 玻璃化页面的配色来源：从条目图标提取色斑主色与卡片色。
 * 详情页与编辑条目页共用，保证同一图标在两页的观感一致。
 */
object GlassPalette {
  private const val ANCHOR_COLOR_COUNT = 4
  private const val MIN_HUE_DISTANCE = 35f
  private val HUE_OFFSETS = intArrayOf(40, -40, 180)

  /**
   * get highlight color
   */
  fun iconColorPair(
    context: Context,
    icon: Drawable
  ): Pair<Int, Int> {
    return with(Dispatchers.IO) {
      val temp =
        IconUtil.getBitmapFromDrawable(context, icon, 40.toPx())
      if (temp == null || temp.isRecycled) {
        return@with Pair(Color.WHITE, ThemeUtil.brandShell(BaseApp.APP))
      }
      val sw = Palette.from(temp)
        .maximumColorCount(16)
        .generate()

      val iconColor = when {
        sw.mutedSwatch != null -> sw.mutedSwatch!!.rgb
        sw.darkMutedSwatch != null -> sw.darkMutedSwatch!!.rgb
        sw.lightMutedSwatch != null -> sw.lightMutedSwatch!!.rgb
        sw.darkVibrantSwatch != null -> sw.darkVibrantSwatch!!.rgb
        sw.lightVibrantSwatch != null -> sw.lightVibrantSwatch!!.rgb
        sw.vibrantSwatch != null -> sw.vibrantSwatch!!.rgb
        else -> ThemeUtil.brandShell(BaseApp.APP)
      }

      val bgColor = if (KpaUtil.isNightMode()) {
        darkenForNight(iconColor)
      } else {
        sw.getLightMutedColor(iconColor)
      }

      return@with Pair(iconColor, bgColor)
    }
  }

  /**
   * 没有可提色的图标时（新建条目 / 只有标准图标）的配色，
   * 与详情页 setIcon 的缺省分支同值，保证两页观感一致
   */
  fun defaultIconColors(): Pair<Int, Int> {
    val defColor = ThemeUtil.brandShell(BaseApp.APP)
    return Pair(defColor, defColor)
  }

  /**
   * 提取图标的多个主色，供动态毛玻璃背景的色斑使用；[icon] 为 null 时返回固定色板
   */
  suspend fun glassColors(
    context: Context,
    icon: Drawable?
  ): List<Int> = withContext(Dispatchers.IO) {
    val bitmap = if (icon == null) {
      null
    } else {
      IconUtil.getBitmapFromDrawable(context, icon, 120.toPx())
    }
    val candidates = if (bitmap == null || bitmap.isRecycled) {
      listOf<Int>()
    } else {
      Palette.from(bitmap)
        .maximumColorCount(24)
        .clearFilters()
        .generate()
        .swatches
        .filter { it.population > 0 }
        .sortedByDescending { it.population }
        .map { it.rgb }
        .distinct()
        .map { boostForGlass(it) }
        .distinct()
    }
    // 同色相只留第一个：单色图标会抽出 4 个几乎相同的颜色，流动就看不出来了
    val colors = mutableListOf<Int>()
    for (color in candidates) {
      if (colors.size == ANCHOR_COLOR_COUNT) {
        break
      }
      if (colors.none { hueDistance(it, color) < MIN_HUE_DISTANCE }) {
        colors.add(color)
      }
    }
    padGlassColors(colors)
    colors.take(ANCHOR_COLOR_COUNT)
  }

  private fun hueDistance(color1: Int, color2: Int): Float {
    val hsl1 = FloatArray(3)
    val hsl2 = FloatArray(3)
    ColorUtils.colorToHSL(color1, hsl1)
    ColorUtils.colorToHSL(color2, hsl2)
    val distance = abs(hsl1[0] - hsl2[0])
    return min(distance, 360f - distance)
  }

  /**
   * 色斑要盖在半透明白 scrim 下面，提饱和度 + 压亮度区间，保证流动时颜色可见
   */
  private fun boostForGlass(color: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color, hsl)
    hsl[1] = (hsl[1] * 1.3f).coerceIn(0.35f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.45f, 0.60f)
    return ColorUtils.HSLToColor(hsl)
  }

  /**
   * 提取色不足 4 个时（灰度 / 单色图标），以已选中的颜色为基准轮流做色相偏移补齐，
   * 保证色斑之间有色相差，流动才看得出来
   */
  private fun padGlassColors(colors: MutableList<Int>) {
    if (colors.isEmpty()) {
      colors.add(0xFF4E85DB.toInt())
    }
    val seedCount = colors.size
    val hsl = FloatArray(3)
    var round = 0
    while (colors.size < ANCHOR_COLOR_COUNT && round < ANCHOR_COLOR_COUNT * HUE_OFFSETS.size) {
      ColorUtils.colorToHSL(colors[round % seedCount], hsl)
      hsl[0] = (hsl[0] + HUE_OFFSETS[round / seedCount % HUE_OFFSETS.size] + 360f) % 360f
      val color = ColorUtils.HSLToColor(hsl)
      if (!colors.contains(color)) {
        colors.add(color)
      }
      round++
    }
  }

  /**
   * 将颜色压暗 + 降饱和,适配夜间模式卡片背景。
   * 混合策略:比例压缩 + clamp,既保留 icon 间色相差异,又有最低保护。
   * L: *0.45,clamp [0.16, 0.30]
   * S: *0.55,clamp [0.10, 0.25]
   * H: 不动
   */
  private fun darkenForNight(color: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color, hsl)
    hsl[2] = (hsl[2] * 0.45f).coerceIn(0.16f, 0.30f)
    hsl[1] = (hsl[1] * 0.55f).coerceIn(0.10f, 0.25f)
    return ColorUtils.HSLToColor(hsl)
  }
}
