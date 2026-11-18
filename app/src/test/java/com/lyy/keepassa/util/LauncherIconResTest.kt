/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import com.lyy.keepassa.R
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 应用内展示的图标资源映射（主页左上角 app_icon 等）。
 * 图标与主题解耦，id 取自独立偏好 set_key_launcher_icon；
 * 没有专属图标的图标（ELK）回落默认 ic_launcher。
 */
class LauncherIconResTest {

  @Test fun iconResOf_sea_returnsSeaResource() {
    assertEquals(R.mipmap.ic_launcher_sea, LauncherIconManager.iconResOf("sea"))
  }

  @Test fun iconResOf_fox_returnsFoxResource() {
    assertEquals(R.mipmap.ic_launcher_fox, LauncherIconManager.iconResOf("fox"))
  }

  @Test fun iconResOf_default_returnsAppIconResource() {
    // 「默认」= 应用级 ic_launcher（真实入口，无专属 alias）
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf("default"))
  }

  @Test fun iconResOf_legacyElkAlias_fallsBackToDefault() {
    // 解耦初版的 "elk" 与「默认」同一资产
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf("elk"))
  }

  @Test fun iconResOf_unknownOrNull_fallsBackToDefault() {
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf(null))
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf("nope"))
  }

  @Test fun fromId_unknownOrNullOrLegacyElk_fallsBackToDefault() {
    assertEquals(LauncherIconManager.Icon.DEFAULT, LauncherIconManager.Icon.fromId(null))
    assertEquals(LauncherIconManager.Icon.DEFAULT, LauncherIconManager.Icon.fromId("nope"))
    assertEquals(LauncherIconManager.Icon.DEFAULT, LauncherIconManager.Icon.fromId("elk"))
  }

  @Test fun icons_coversAllLauncherAssets() {
    assertEquals(
      listOf(
        R.mipmap.ic_launcher,
        R.mipmap.ic_launcher_sea,
        R.mipmap.ic_launcher_fox
      ),
      LauncherIconManager.icons.map { it.res }
    )
  }
}
