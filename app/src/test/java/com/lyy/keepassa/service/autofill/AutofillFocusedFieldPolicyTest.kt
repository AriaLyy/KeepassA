/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutofillFocusedFieldPolicyTest {

  @Test fun strictEvidence_ignoresFocusedWebInputWithoutEvidence() {
    assertTrue(
      AutofillFocusedFieldPolicy.shouldIgnoreUnclassifiedWebInput(
        strictWebEvidence = true,
        focusedIdIsWebInput = true,
        focusedIdIsClassified = false
      )
    )
  }

  @Test fun strictEvidence_keepsFocusedClassifiedWebInput() {
    assertFalse(
      AutofillFocusedFieldPolicy.shouldIgnoreUnclassifiedWebInput(
        strictWebEvidence = true,
        focusedIdIsWebInput = true,
        focusedIdIsClassified = true
      )
    )
  }

  @Test fun strictEvidence_keepsFieldWithoutHtmlDescription() {
    // 被 Chromium 剥光 htmlInfo 的字段无法判断有没有证据,不拦
    assertFalse(
      AutofillFocusedFieldPolicy.shouldIgnoreUnclassifiedWebInput(
        strictWebEvidence = true,
        focusedIdIsWebInput = false,
        focusedIdIsClassified = false
      )
    )
  }

  @Test fun legacyBehavior_neverIgnoresFocusedWebInput() {
    assertFalse(
      AutofillFocusedFieldPolicy.shouldIgnoreUnclassifiedWebInput(
        strictWebEvidence = false,
        focusedIdIsWebInput = true,
        focusedIdIsClassified = false
      )
    )
  }
}
