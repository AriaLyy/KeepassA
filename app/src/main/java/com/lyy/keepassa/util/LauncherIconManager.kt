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
import android.content.Intent
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.preference.PreferenceManager
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.util.cloud.merge.pending.AppForegroundState
import timber.log.Timber

/**
 * 桌面图标切换的 Android 适配层：把 [LauncherIconPolicy] 的决策落到 PackageManager。
 *
 * - 图标与主题解耦，由独立偏好 `set_key_launcher_icon` 决定，[saveIcon] 选择、
 *   [syncIcon] 收敛组件状态；
 * - 有专属图标的图标（SEA/FOX）走清单里默认禁用的 activity-alias，
 *   没有的（ELK）回落真实 LauncherActivity；
 * - alias 生效期间真实 LauncherActivity 是禁用态，显式 Intent 打它会
 *   ActivityNotFoundException，应用内一切「回应用」的 Intent 必须改走
 *   [launcherComponent] 解析出的当前入口；
 * - 所有写入带 DONT_KILL_APP，切换时进程不被杀。
 */
object LauncherIconManager {

  /** 默认入口：真实 LauncherActivity，ELK 图标的桌面入口就是它 */
  const val DEFAULT_ENTRY = "com.lyy.keepassa.view.launcher.LauncherActivity"

  /** 切图标后轮询自愈：间隔与次数（系统收栈拆 3 个页面偶尔超过单次 600ms 窗口） */
  private const val ICON_RELAUNCH_DELAY = 600L
  private const val ICON_RELAUNCH_ATTEMPTS = 3

  private const val SEA_ALIAS = "com.lyy.keepassa.view.launcher.LauncherAliasSea"
  private const val FOX_ALIAS = "com.lyy.keepassa.view.launcher.LauncherAliasFox"

  /**
   * 可选图标。id 即偏好取值；entry 为 null 表示用默认真实入口。
   * 「默认」就是应用级 ic_launcher（麋鹿设计）——没有另一张独立的默认图，
   * 旧值 "elk" 作别名映射到它，避免选择器里出现两张一样的卡。
   * 后续图标在清单加入口、这里登记一行即可。
   */
  enum class Icon(
    val id: String,
    @StringRes val nameRes: Int,
    val entry: String?,
    @DrawableRes val res: Int
  ) {
    DEFAULT("default", R.string.icon_pkg_default, null, R.mipmap.ic_launcher),
    SEA("sea", R.string.theme_pkg_sea, SEA_ALIAS, R.mipmap.ic_launcher_sea),
    FOX("fox", R.string.theme_pkg_fox, FOX_ALIAS, R.mipmap.ic_launcher_fox);

    companion object {

      fun fromId(id: String?): Icon = when (id) {
        // 解耦初版把默认图标记作 elk，与「默认」同资产，读旧偏好时归一
        "elk" -> DEFAULT
        else -> entries.firstOrNull { it.id == id } ?: DEFAULT
      }
    }
  }

  val icons: List<Icon> get() = Icon.entries.toList()

  private val ALL_ENTRIES: List<String> = listOf(DEFAULT_ENTRY, SEA_ALIAS, FOX_ALIAS)

  private val ICON_ENTRIES: Map<String, String> =
    Icon.entries.filter { it.entry != null }.associate { it.id to it.entry!! }

  /**
   * 应用内展示用的图标资源（主页左上角 app_icon 等）。
   * 桌面图标由 alias 承担，应用内没有 alias 可指，走同一套映射查资源。
   */
  @JvmStatic
  fun iconResOf(iconId: String?): Int = Icon.fromId(iconId).res

  /** 当前图标的应用内资源 */
  @JvmStatic
  fun iconRes(context: Context): Int = iconResOf(currentIcon(context).id)

  /**
   * 当前选中的图标。偏好缺席（首次运行/升级上来）时从旧版本的主题联动结果迁移：
   * 解耦前桌面图标是切主题时被顺手切的，沿用当时的图标，升级不跳变。
   */
  @JvmStatic
  fun currentIcon(context: Context): Icon {
    val prefs = PreferenceManager.getDefaultSharedPreferences(context)
    val saved = prefs.getString(context.getString(R.string.set_key_launcher_icon), null)
    if (saved != null) {
      return Icon.fromId(saved)
    }
    val migrated = Icon.fromId(ThemeUtil.current(context).id)
    prefs.edit()
      .putString(context.getString(R.string.set_key_launcher_icon), migrated.id)
      .apply()
    return migrated
  }

  /** 选择图标：写偏好并立即收敛桌面入口 */
  fun saveIcon(context: Context, icon: Icon) {
    PreferenceManager.getDefaultSharedPreferences(context)
      .edit()
      .putString(context.getString(R.string.set_key_launcher_icon), icon.id)
      .apply()
    syncIcon(context)
    // 翻面会禁用旧桌面入口，以它为根的任务栈会被系统收掉（DONT_KILL_APP 拦不住这一步）。
    // 收栈是异步的，单次检查可能赶上拆除中途（foreground 还没掉下来），轮询直到确认；
    // 应用真被收到后台就把当前入口拉起来，用户停在桌面会以为闪退——进程与已开数据库都还在，直达原页面
    rescueIfBackgrounded(ICON_RELAUNCH_ATTEMPTS)
  }

  private fun rescueIfBackgrounded(attempt: Int) {
    BaseApp.handler.postDelayed({
      when {
        !AppForegroundState.isForeground -> {
          try {
            BaseApp.APP.startActivity(
              Intent().setComponent(launcherComponent(BaseApp.APP))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
          } catch (e: Exception) {
            Timber.e(e, "relaunch after icon switch failed")
          }
        }
        // 还在前台：要么栈没被收（部分系统不收），要么拆除未完，留着余量再确认
        attempt > 1 -> rescueIfBackgrounded(attempt - 1)
      }
    }, ICON_RELAUNCH_DELAY)
  }

  /**
   * 把桌面入口收敛到当前图标上。幂等：状态已一致时不产生任何写入，
   * 因此进程启动时调一次还能顺带自愈（备份恢复、pm clear 后组件态与偏好不一致）。
   */
  fun syncIcon(context: Context) {
    apply(context, currentIcon(context))
  }

  private fun apply(context: Context, icon: Icon) {
    val pm = context.packageManager
    val pkg = context.packageName
    val installed = ALL_ENTRIES.filter { exists(pm, pkg, it) }.toSet()
    val enabled = ALL_ENTRIES.filter { isEnabled(pm, pkg, it) }.toSet()
    val target = LauncherIconPolicy.target(icon.id, ICON_ENTRIES, DEFAULT_ENTRY, installed)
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
      "launcher icon id=%s, installed=%s, enabled=%s, target=%s",
      icon.id, installed, enabled, target
    )
  }

  /**
   * 显式启动应用时当前可用的入口组件。优先当前图标的目标入口，
   * 避开「切换中途两个入口同时启用」的瞬态读到即将被禁用的那一个。
   */
  fun launcherComponent(context: Context): ComponentName {
    val pm = context.packageManager
    val pkg = context.packageName
    val installed = ALL_ENTRIES.filter { exists(pm, pkg, it) }.toSet()
    val enabled = ALL_ENTRIES.filter { isEnabled(pm, pkg, it) }.toSet()
    val prefer = LauncherIconPolicy.target(
      currentIcon(context).id, ICON_ENTRIES, DEFAULT_ENTRY, installed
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
