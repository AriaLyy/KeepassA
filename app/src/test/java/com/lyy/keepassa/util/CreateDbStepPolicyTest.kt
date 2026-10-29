/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 建库流程「上一步」决策的单测。
 * Crashlytics 088680ab：Activity 重建后视图状态可能恢复出可点的上一步按钮，
 * 但 secondFragment 引用已丢，upFragment 里 !! 直接 NPE。这里钉住两条契约。
 */
class CreateDbStepPolicyTest {

  @Test fun up_secondFragmentAlive_animatesBackWithSharedElement() {
    val action = CreateDbStepPolicy.resolveUp(hasSecondFragment = true)
    assertEquals(CreateDbStepPolicy.UpAction.ANIMATE_BACK, action)
  }

  @Test fun up_secondFragmentLost_resetToFirstWithoutAnim() {
    val action = CreateDbStepPolicy.resolveUp(hasSecondFragment = false)
    assertEquals(CreateDbStepPolicy.UpAction.RESET_TO_FIRST, action)
  }
}
