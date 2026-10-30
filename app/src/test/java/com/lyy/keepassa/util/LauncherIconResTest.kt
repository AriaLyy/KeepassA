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
 * 应用内展示的主题图标资源映射（主页左上角 app_icon 等）。
 * 桌面图标靠 activity-alias 切换，应用内的图标要走资源映射，
 * 没有专属图标的主题回落默认 ic_launcher。
 */
class LauncherIconResTest {

  @Test fun iconResOf_sea_returnsSeaResource() {
    assertEquals(R.mipmap.ic_launcher_sea, LauncherIconManager.iconResOf("sea"))
  }

  @Test fun iconResOf_fox_returnsFoxResource() {
    assertEquals(R.mipmap.ic_launcher_fox, LauncherIconManager.iconResOf("fox"))
  }

  @Test fun iconResOf_themeWithoutIcon_fallsBackToDefault() {
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf("elk"))
  }

  @Test fun iconResOf_unknownOrNull_fallsBackToDefault() {
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf(null))
    assertEquals(R.mipmap.ic_launcher, LauncherIconManager.iconResOf("nope"))
  }
}
