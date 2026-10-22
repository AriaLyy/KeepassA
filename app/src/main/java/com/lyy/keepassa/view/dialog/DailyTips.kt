/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.dialog

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.lyy.keepassa.R

/**
 * 一条每日提示：标题 + 引导步骤（换行分隔），可选配图。
 * 新提示往 [DailyTips.all] 末尾追加即可，轮换会自动覆盖到。
 */
data class DailyTip(
  @StringRes val titleRes: Int,
  @StringRes val stepsRes: Int,
  val images: List<Int> = emptyList()
)

/**
 * 每日提示目录，每天按顺序轮换一条，引导用户发现功能。
 */
object DailyTips {

  private val coreTips: List<DailyTip> = listOf(
    DailyTip(
      R.string.tip_dark_mode_title,
      R.string.tip_dark_mode_steps,
      listOf(R.drawable.tip_1_0, R.drawable.tip_1_1)
    ),
    DailyTip(
      R.string.tip_theme_pkg_title,
      R.string.tip_theme_pkg_steps
    ),
    DailyTip(
      R.string.tip_totp_bar_title,
      R.string.tip_totp_bar_steps
    )
  )

  // 凭据提供方引导只在 Android 14+ 展示，低版本没有这个设置项
  private val cmProviderTip = DailyTip(
    R.string.tip_cm_provider_title,
    R.string.tip_cm_provider_steps
  )

  /**
   * 当前设备可展示的全部提示。设备能力不变，列表大小在会话间稳定，
   * 已保存的轮换进度不会越界。
   */
  val all: List<DailyTip>
    get() = buildTips(supportsCmProvider = Build.VERSION.SDK_INT >= 34)

  fun buildTips(supportsCmProvider: Boolean): List<DailyTip> =
    if (supportsCmProvider) coreTips + cmProviderTip else coreTips

  /**
   * 下一条要展示的提示：接着上一次的进度顺序轮换，
   * 就算用户不是每天打开，也能把每条提示都看完。
   */
  fun nextIndex(lastIndex: Int): Int =
    if (all.isEmpty()) 0 else (lastIndex + 1).mod(all.size)
}
