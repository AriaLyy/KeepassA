/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.dialog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyTipsTest {

  @Test fun cmProviderTipAppendedOnlyWhenSupported() {
    val withCm = DailyTips.buildTips(supportsCmProvider = true)
    val withoutCm = DailyTips.buildTips(supportsCmProvider = false)
    assertEquals(withoutCm.size + 1, withCm.size)
    assertEquals(withoutCm, withCm.dropLast(1))
    assertTrue(withCm.last() !in withoutCm)
  }

  @Test fun nextIndexStaysInBounds() {
    val size = DailyTips.all.size
    repeat(size + 3) { i ->
      assertTrue(DailyTips.nextIndex(i) in 0 until size)
    }
  }
}
