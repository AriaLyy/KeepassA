/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.lyy.keepassa.R
import timber.log.Timber

/**
 * 桌面图标切换的 Android 适配层：把 [LauncherIconPolicy] 的决策落到 PackageManager。
 *
 * - 切主题时 [syncTheme]：目标是主题专属 alias（清单里默认禁用的 activity-alias），
 *   同时禁用其余入口——桌面图标跟着当前启用的入口走，这就完成了「换图标」；
 * - 主题没有专属图标（如 ELK，或 alias 没打进包里）时回落真实 LauncherActivity；
 * - alias 生效期间真实 LauncherActivity 是禁用态，显式 Intent 打它会
 *   ActivityNotFoundException，应用内一切「回应用」的 Intent 必须改走
 *   [launcherComponent] 解析出的当前入口；
 * - 所有写入带 DONT_KILL_APP，切换时进程不被杀。
 */
object LauncherIconManager {

  /** 默认入口：真实 LauncherActivity，ELK（默认主题）的图标就是它 */
  const val DEFAULT_ENTRY = "com.lyy.keepassa.view.launcher.LauncherActivity"

  /**
   * 注册了专属桌面图标的主题 → alias 完整类名。
   * ELK 用默认入口不登记；后续主题出图标时在清单加 alias、这里登记一行即可。
   */
  val THEME_ICON_ENTRIES: Map<String, String> = mapOf(
    ThemeUtil.Spec.SEA.id to "com.lyy.keepassa.view.launcher.LauncherAliasSea",
    ThemeUtil.Spec.FOX.id to "com.lyy.keepassa.view.launcher.LauncherAliasFox"
  )

  private val ALL_ENTRIES: List<String> = listOf(DEFAULT_ENTRY) + THEME_ICON_ENTRIES.values

  /**
   * 应用内展示用的主题图标资源（主页左上角 app_icon 等）。
   * 桌面图标由 alias 承担，应用内没有 alias 可指，走同一套映射查资源；
   * 没有专属图标的主题回落默认 ic_launcher（资源含 v26 adaptive 与各密度位图，全版本可引）。
   */
  @JvmStatic
  fun iconResOf(themeId: String?): Int {
    return when (themeId) {
      ThemeUtil.Spec.SEA.id -> R.mipmap.ic_launcher_sea
      ThemeUtil.Spec.FOX.id -> R.mipmap.ic_launcher_fox
      else -> R.mipmap.ic_launcher
    }
  }

  /** 当前主题的应用内图标资源 */
  @JvmStatic
  fun iconRes(context: Context): Int = iconResOf(ThemeUtil.current(context).id)

  /**
   * 把桌面入口收敛到主题对应的图标上。幂等：状态已一致时不产生任何写入，
   * 因此进程启动时调一次还能顺带自愈（备份恢复、pm clear 后组件态与偏好不一致）。
   */
  fun syncTheme(context: Context, themeId: String?) {
    val pm = context.packageManager
    val pkg = context.packageName
    val installed = ALL_ENTRIES.filter { exists(pm, pkg, it) }.toSet()
    val enabled = ALL_ENTRIES.filter { isEnabled(pm, pkg, it) }.toSet()
    val target = LauncherIconPolicy.target(themeId, THEME_ICON_ENTRIES, DEFAULT_ENTRY, installed)
    for (op in LauncherIconPolicy.plan(target, ALL_ENTRIES, enabled)) {
      pm.setComponentEnabledSetting(
        ComponentName(pkg, op.component),
        if (op.enable) {
          PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
          PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        },
        PackageManager.DONT_KILL_APP
      )
    }
    Timber.i(
      "theme icon themeId=%s, installed=%s, enabled=%s, target=%s",
      themeId, installed, enabled, target
    )
  }

  /**
   * 显式启动应用时当前可用的入口组件。优先当前主题的目标入口，
   * 避开「切换中途两个入口同时启用」的瞬态读到即将被禁用的那一个。
   */
  fun launcherComponent(context: Context): ComponentName {
    val pm = context.packageManager
    val pkg = context.packageName
    val installed = ALL_ENTRIES.filter { exists(pm, pkg, it) }.toSet()
    val enabled = ALL_ENTRIES.filter { isEnabled(pm, pkg, it) }.toSet()
    val prefer = LauncherIconPolicy.target(
      ThemeUtil.current(context).id, THEME_ICON_ENTRIES, DEFAULT_ENTRY, installed
    )
    return ComponentName(pkg, LauncherIconPolicy.enabledEntry(prefer, enabled, DEFAULT_ENTRY))
  }

  private fun exists(pm: PackageManager, pkg: String, cls: String): Boolean = try {
    // alias 清单默认禁用，getActivityInfo 对禁用态组件会抛 NameNotFoundException，
    // 必须带 MATCH_DISABLED_COMPONENTS 才查得到（否则永远判定“未安装”，回落默认图标）
    pm.getActivityInfo(
      ComponentName(pkg, cls),
      PackageManager.MATCH_DISABLED_COMPONENTS
    ) != null
  } catch (e: Exception) {
    // NameNotFoundException：该组件不在安装包里（老版本升级上来 / alias 被裁）
    false
  }

  private fun isEnabled(pm: PackageManager, pkg: String, cls: String): Boolean {
    return when (pm.getComponentEnabledSetting(ComponentName(pkg, cls))) {
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER -> false
      // DEFAULT：按清单初始值解析——真实入口默认启用，alias 默认禁用
      else -> cls == DEFAULT_ENTRY
    }
  }
}
