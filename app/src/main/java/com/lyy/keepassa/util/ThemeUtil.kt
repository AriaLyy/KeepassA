package com.lyy.keepassa.util

import android.content.Context
import androidx.core.content.ContextCompat
import com.lyy.keepassa.R

/**
 * @Author laoyuyu
 * @Description
 * @Date 14:12 2024/9/13
 **/
object ThemeUtil {

  fun getThemeMainBg(): Int {
    return R.drawable.theme_elk_main_bg
  }

  /**
   * 主屏流动底色的色斑，和下拉刷新指示器用同一组品牌色。
   * 整屏统一，不按条目图标抽色：详情页整页只从单个条目图标取色，
   * 列表一屏十几张不同品牌 logo 逐行抽色会直接糊成彩虹列表。
   */
  fun getGlassBgColors(context: Context): List<Int> = listOf(
    ContextCompat.getColor(context, R.color.colorPrimary),
    ContextCompat.getColor(context, R.color.glass_blob_violet),
    ContextCompat.getColor(context, R.color.glass_blob_cyan)
  )
}
