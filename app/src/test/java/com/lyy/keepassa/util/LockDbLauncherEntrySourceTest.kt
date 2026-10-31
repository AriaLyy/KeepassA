/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * lockDb 启动解锁页必须走当前启用入口。主题图标 alias 生效期间真实
 * LauncherActivity 是禁用态，硬编码类名显式启动会 ActivityNotFoundException
 * （Crashlytics 68e566ba，alias 主题下锁库即崩）。
 */
class LockDbLauncherEntrySourceTest {

  private fun lockDbMethod(): String {
    val source = File("src/main/java/com/lyy/keepassa/util/KeepassAUtil.kt").readText()
    return source.substringAfter("fun lockDb(")
      .substringBefore("\n  /**\n   * 判断颜色是不是亮色")
  }

  @Test fun lockDbNeverHardcodesRealLauncherActivityClassName() {
    assertFalse(lockDbMethod().contains("view.launcher.LauncherActivity"))
  }

  @Test fun lockDbResolvesLauncherEntryViaLauncherIconManager() {
    assertTrue(lockDbMethod().contains("LauncherIconManager.launcherComponent"))
  }
}
