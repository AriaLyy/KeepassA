/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

/**
 * 桌面图标切换的纯决策层：图标 → 入口组件的映射、组件开关的最小操作序列、
 * 显式启动时应使用的入口。
 *
 * 入口组件一律用「完整类名字符串」表示——activity-alias 在清单里也只是个伪类名，
 * 这里不依赖任何 Android 类，所有状态组合都能在 JVM 单测里穷举。
 *
 * 约定：同一时刻恰好只有一个桌面入口处于启用状态；
 * 默认图标（ELK）直接用真实 LauncherActivity，SEA/FOX 走各自的 alias。
 */
object LauncherIconPolicy {

  /** 一次组件开关操作 */
  data class Op(val component: String, val enable: Boolean)

  /**
   * 图标对应的入口组件：
   * 图标注册了专属 alias、且 alias 确实装进了包里 → 该 alias；
   * 否则（图标没配 alias / alias 缺失 / 图标 id 无效）→ 默认入口。
   */
  fun target(
    iconId: String?,
    entries: Map<String, String>,
    defaultEntry: String,
    installed: Set<String>
  ): String {
    val alias = iconId?.let(entries::get)
    return if (alias != null && alias in installed) alias else defaultEntry
  }

  /**
   * 从当前启用集合走到目标态的最小操作序列。
   * - 已是目标态 → 空（幂等，不写多余状态、不触发多余广播）
   * - 所有 enable 排在所有 disable 之前：迁移途中任何时刻都至少留一个桌面入口，
   *   先关后开会让部分桌面在空窗期把图标当成已卸载直接删掉
   */
  fun plan(target: String, all: List<String>, enabled: Set<String>): List<Op> {
    val enables = if (target in enabled) emptyList() else listOf(Op(target, enable = true))
    val disables = all
      .filter { it != target && it in enabled }
      .map { Op(it, enable = false) }
    return enables + disables
  }

  /**
   * 显式启动应用（通知、autofill 回跳、自重启）时该用的入口：
   * 优先 [prefer]（一般是当前主题的入口——alias 生效期间真实 LauncherActivity
   * 是禁用态，显式 Intent 打它会直接 ActivityNotFoundException）；
   * [prefer] 没启用就在已启用里挑一个；全没启用回落默认。
   */
  fun enabledEntry(
    prefer: String?,
    enabled: Set<String>,
    defaultEntry: String
  ): String = when {
    prefer != null && prefer in enabled -> prefer
    enabled.isNotEmpty() -> enabled.first()
    else -> defaultEntry
  }
}
