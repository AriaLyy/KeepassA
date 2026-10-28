/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.service.credential

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.preference.PreferenceManager
import com.lyy.keepassa.R

/**
 * 凭据提供方总开关：用户意图记录在默认 SP，落到 [KeepassACredentialProviderService]
 * 的组件启用状态。关闭后系统"密码、通行密钥和自动填充"列表不再显示 KeepassA；
 * 组件禁用不会解绑已被系统绑定的服务实例，所以服务的 onBegin* 回调里还会再查一次
 * [isEnabled] 兜底。传统 AutoFillService 不受影响。
 */
object CredentialProviderGate {

  /** 凭据提供方仅 Android 14+ 存在，低版本没有这个能力，设置项应隐藏 */
  @JvmStatic
  fun isSupported(): Boolean = Build.VERSION.SDK_INT >= 34

  @JvmStatic
  fun isEnabled(context: Context): Boolean =
    PreferenceManager.getDefaultSharedPreferences(context)
      .getBoolean(context.getString(R.string.set_key_credential_provider_switch), true)

  /** 用户有没有表过态；没表过态就不去动组件状态 */
  @JvmStatic
  fun hasUserChoice(context: Context): Boolean =
    PreferenceManager.getDefaultSharedPreferences(context)
      .contains(context.getString(R.string.set_key_credential_provider_switch))

  /** 把 SP 里的用户意图落到组件状态；App 启动时调用可自愈重装/恢复备份造成的漂移 */
  @JvmStatic
  fun apply(context: Context) {
    // 默认值是 true，无条件 apply 会把外部（adb / 其它工具）手动禁用的组件重新启用
    if (!hasUserChoice(context)) {
      return
    }
    apply(context, isEnabled(context))
  }

  @JvmStatic
  fun apply(context: Context, enabled: Boolean) {
    if (!isSupported()) return
    context.packageManager.setComponentEnabledSetting(
      ComponentName(context, KeepassACredentialProviderService::class.java),
      componentState(enabled),
      PackageManager.DONT_KILL_APP
    )
  }

  fun componentState(enabled: Boolean): Int =
    if (enabled) {
      PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    } else {
      PackageManager.COMPONENT_ENABLED_STATE_DISABLED
    }
}
