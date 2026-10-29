/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 桌面图标切换决策层的单测。组件一律用完整类名字符串表示
 * （activity-alias 在清单里也是个伪类名），不依赖任何 Android 类。
 */
class LauncherIconPolicyTest {

  private val defaultEntry = "com.lyy.keepassa.view.launcher.LauncherActivity"
  private val seaAlias = "com.lyy.keepassa.view.launcher.LauncherAliasSea"
  private val foxAlias = "com.lyy.keepassa.view.launcher.LauncherAliasFox"
  private val entries = mapOf("sea" to seaAlias, "fox" to foxAlias)
  private val all = listOf(defaultEntry, seaAlias, foxAlias)

  // ---------- target：主题 -> 图标入口 ----------

  @Test fun target_themeHasAliasAndInstalled_returnsAlias() {
    val target = LauncherIconPolicy.target("sea", entries, defaultEntry, installed = all.toSet())

    assertEquals(seaAlias, target)
  }

  @Test fun target_themeWithoutEntry_fallsBackToDefault() {
    // ELK 是默认主题，不注册专属 alias
    val target = LauncherIconPolicy.target("elk", entries, defaultEntry, installed = all.toSet())

    assertEquals(defaultEntry, target)
  }

  @Test fun target_aliasNotInstalled_fallsBackToDefault() {
    val target = LauncherIconPolicy.target(
      "fox", entries, defaultEntry, installed = setOf(defaultEntry, seaAlias)
    )

    assertEquals(defaultEntry, target)
  }

  @Test fun target_nullThemeId_fallsBackToDefault() {
    val target = LauncherIconPolicy.target(null, entries, defaultEntry, installed = all.toSet())

    assertEquals(defaultEntry, target)
  }

  @Test fun target_unknownThemeId_fallsBackToDefault() {
    val target = LauncherIconPolicy.target("nope", entries, defaultEntry, installed = all.toSet())

    assertEquals(defaultEntry, target)
  }

  // ---------- plan：状态迁移操作序列 ----------

  @Test fun plan_switchToAlias_enablesTargetThenDisablesOthers() {
    val ops = LauncherIconPolicy.plan(seaAlias, all, enabled = setOf(defaultEntry))

    assertEquals(
      listOf(
        LauncherIconPolicy.Op(seaAlias, enable = true),
        LauncherIconPolicy.Op(defaultEntry, enable = false)
      ),
      ops
    )
  }

  @Test fun plan_switchBackToDefault_enablesDefaultThenDisablesAliases() {
    val ops = LauncherIconPolicy.plan(defaultEntry, all, enabled = setOf(seaAlias))

    assertEquals(
      listOf(
        LauncherIconPolicy.Op(defaultEntry, enable = true),
        LauncherIconPolicy.Op(seaAlias, enable = false)
      ),
      ops
    )
  }

  @Test fun plan_alreadyAtTarget_emitsNothing() {
    val ops = LauncherIconPolicy.plan(seaAlias, all, enabled = setOf(seaAlias))

    assertTrue(ops.isEmpty())
  }

  @Test fun plan_staleEntriesEnabled_onlyDisablesStaleOnes() {
    val ops = LauncherIconPolicy.plan(seaAlias, all, enabled = setOf(seaAlias, defaultEntry, foxAlias))

    assertEquals(
      listOf(
        LauncherIconPolicy.Op(defaultEntry, enable = false),
        LauncherIconPolicy.Op(foxAlias, enable = false)
      ),
      ops
    )
  }

  @Test fun plan_allDisabled_recoversByEnablingTargetOnly() {
    val ops = LauncherIconPolicy.plan(seaAlias, all, enabled = emptySet())

    assertEquals(listOf(LauncherIconPolicy.Op(seaAlias, enable = true)), ops)
  }

  @Test fun plan_enableAlwaysComesBeforeDisable_neverZeroLauncherEntries() {
    val ops = LauncherIconPolicy.plan(foxAlias, all, enabled = setOf(defaultEntry, seaAlias))

    val lastEnableIdx = ops.indexOfLast { it.enable }
    val firstDisableIdx = ops.indexOfFirst { !it.enable }
    if (lastEnableIdx >= 0 && firstDisableIdx >= 0) {
      assertTrue("enable 必须全部排在 disable 之前", lastEnableIdx < firstDisableIdx)
    }

    // 逐步应用操作，任何中间时刻都至少留一个入口
    var enabledNow = setOf(defaultEntry, seaAlias)
    for (op in ops) {
      enabledNow = if (op.enable) enabledNow + op.component else enabledNow - op.component
      assertTrue("中途不能出现零入口状态", enabledNow.isNotEmpty())
    }
    assertEquals(setOf(foxAlias), enabledNow)
  }

  // ---------- enabledEntry：显式启动用哪个入口 ----------

  @Test fun enabledEntry_preferredEntryEnabled_returnsPreferred() {
    val entry = LauncherIconPolicy.enabledEntry(
      prefer = seaAlias, enabled = setOf(seaAlias), defaultEntry = defaultEntry
    )

    assertEquals(seaAlias, entry)
  }

  @Test fun enabledEntry_preferredDisabled_returnsAnyEnabledEntry() {
    val entry = LauncherIconPolicy.enabledEntry(
      prefer = defaultEntry, enabled = setOf(foxAlias), defaultEntry = defaultEntry
    )

    assertEquals(foxAlias, entry)
  }

  @Test fun enabledEntry_noneEnabled_returnsDefault() {
    val entry = LauncherIconPolicy.enabledEntry(
      prefer = seaAlias, enabled = emptySet(), defaultEntry = defaultEntry
    )

    assertEquals(defaultEntry, entry)
  }
}
