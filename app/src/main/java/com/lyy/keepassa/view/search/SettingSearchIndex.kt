/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.view.search

import android.content.Context
import com.lyy.keepassa.R
import com.lyy.keepassa.view.setting.SettingActivity

/**
 * 可搜索的设置项索引；命中后经 [com.lyy.keepassa.router.ActivityRouter.toAppSetting]
 * 直达对应设置页并滚动高亮（scrollKey 与 preference key 同源）
 */
data class SettingEntry(
  val type: Int,
  val keyRes: Int,
  val titleRes: Int,
  val aliases: List<String> = emptyList(),
)

object SettingSearchIndex {

  private val entries = listOf(
      // 应用设置
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_quick_unlock, R.string.open_quick_unlock,
          listOf("quick", "unlock")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_quick_pass_type, R.string.quick_pass_type,
          listOf("pass", "key")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_quick_pass_len, R.string.quick_pass_len_title,
          listOf("pass")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_lock_screen_auto_lock_db,
          R.string.set_title_screen_lock, listOf("lock", "screen")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_open_kpa_ime, R.string.set_open_kpa_ime_title,
          listOf("ime", "keyboard")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_ime_keyboard_haptic_feedback,
          R.string.set_title_ime_keyboard_haptic_feedback, listOf("ime", "keyboard", "haptic")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_fingerprint_unlock,
          R.string.fingerprint_unlock, listOf("fingerprint", "biometric")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_open_auto_fill, R.string.set_open_auto_fill_title,
          listOf("autofill", "fill")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_credential_manager_settings,
          R.string.credential_manager_settings_title, listOf("credential", "passkey")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_credential_provider_switch,
          R.string.set_title_credential_provider_switch, listOf("credential", "passkey")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_supported_browsers,
          R.string.supported_browsers_title, listOf("browser", "autofill")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_autofill_ignored_apps,
          R.string.autofill_ignored_apps_title, listOf("ignore", "block", "autofill")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_ui_setting, R.string.ui_setting,
          listOf("theme", "appearance")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_language, R.string.set_key_value,
          listOf("language")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_version_log, R.string.version_log,
          listOf("version", "update", "log")
      ),
      SettingEntry(
          SettingActivity.TYPE_APP, R.string.set_key_license, R.string.license,
          listOf("license", "open source")
      ),
      // 界面设置
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_main_allow_show_entries,
          R.string.set_key_title_main_allow_show_entries, listOf("home", "entry")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_need_root_check,
          R.string.set_key_title_opr_env_check, listOf("root", "env")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_loading_anim,
          R.string.set_key_title_close_load_anim, listOf("anim", "loading")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_main_show_totp_tab,
          R.string.set_key_main_show_totp_tab_title, listOf("totp", "tab")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_theme_pkg, R.string.set_key_theme_pkg_title,
          listOf("theme")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_launcher_icon,
          R.string.set_key_launcher_icon_title, listOf("icon", "launcher")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_theme_style,
          R.string.set_key_theme_style_title, listOf("theme", "dark")
      ),
      SettingEntry(
          SettingActivity.TYPE_UI, R.string.set_key_tip_of_day, R.string.title_tip_of_day,
          listOf("tip")
      ),
  )

  /**
   * 按标题（跟随系统语言）与别名过滤设置项
   */
  fun search(context: Context, query: String): List<SettingEntry> {
    val q = query.trim()
    if (q.isEmpty()) {
      return emptyList()
    }
    return entries.filter { entry ->
      context.getString(entry.titleRes).contains(q, true) ||
          entry.aliases.any { it.contains(q, true) }
    }
  }
}
