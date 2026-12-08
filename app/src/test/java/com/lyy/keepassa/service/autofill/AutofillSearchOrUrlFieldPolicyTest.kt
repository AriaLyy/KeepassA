/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import android.view.autofill.AutofillId
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutofillSearchOrUrlFieldPolicyTest {

  @Test fun onlySearchOrUrlClassifiedFields_areIgnored() {
    val urlFieldId = mockk<AutofillId>()

    assertTrue(
      AutofillSearchOrUrlFieldPolicy.shouldIgnoreClassifiedFields(
        classifiedIds = setOf(urlFieldId),
        searchOrUrlIds = setOf(urlFieldId)
      )
    )
  }

  @Test fun classifiedWebCredentialField_isKept() {
    val urlFieldId = mockk<AutofillId>()
    val webFieldId = mockk<AutofillId>()

    assertFalse(
      AutofillSearchOrUrlFieldPolicy.shouldIgnoreClassifiedFields(
        classifiedIds = setOf(urlFieldId, webFieldId),
        searchOrUrlIds = setOf(urlFieldId)
      )
    )
  }

  @Test fun emptyClassifiedFields_areNotIgnored() {
    val urlFieldId = mockk<AutofillId>()

    assertFalse(
      AutofillSearchOrUrlFieldPolicy.shouldIgnoreClassifiedFields(
        classifiedIds = emptySet(),
        searchOrUrlIds = setOf(urlFieldId)
      )
    )
  }

  @Test fun emptySearchOrUrlIds_doesNotIgnore() {
    val webFieldId = mockk<AutofillId>()

    // 没有 URL/搜索栏信息时不应该错误丢弃已分类字段。
    assertFalse(
      AutofillSearchOrUrlFieldPolicy.shouldIgnoreClassifiedFields(
        classifiedIds = setOf(webFieldId),
        searchOrUrlIds = emptySet()
      )
    )
  }

  @Test fun browserNativeViewWithoutHtmlInfo_isBrowserChromeInput() {
    // Edge/Chrome 裸 EditText 模式下,浏览器自带搜索框/地址栏是原生 view:
    // idEntry 可解析、无 htmlInfo、身上无凭证标记。
    assertTrue(
      AutofillSearchOrUrlFieldPolicy.isBrowserChromeInput(
        isBrowser = true,
        hasHtmlInfo = false,
        idEntry = "url_bar",
        hasCredentialMarker = false
      )
    )
  }

  @Test fun virtualWebFieldWithoutIdEntry_isNotBrowserChromeInput() {
    // 被剥光元数据的网页字段是 virtual view,idEntry 恒为 null,
    // 必须保留原有登录字段识别/兜底路径,不能误判成浏览器控件。
    assertFalse(
      AutofillSearchOrUrlFieldPolicy.isBrowserChromeInput(
        isBrowser = true,
        hasHtmlInfo = false,
        idEntry = null,
        hasCredentialMarker = false
      )
    )
    assertFalse(
      AutofillSearchOrUrlFieldPolicy.isBrowserChromeInput(
        isBrowser = true,
        hasHtmlInfo = false,
        idEntry = "",
        hasCredentialMarker = false
      )
    )
  }

  @Test fun fieldWithHtmlInfo_isNotBrowserChromeInput() {
    // 带 htmlInfo 的是网页字段(W3C 路径),与浏览器原生控件无关。
    assertFalse(
      AutofillSearchOrUrlFieldPolicy.isBrowserChromeInput(
        isBrowser = true,
        hasHtmlInfo = true,
        idEntry = "url_bar",
        hasCredentialMarker = false
      )
    )
  }

  @Test fun nonBrowserAppField_isNeverBrowserChromeInput() {
    // 原生 App 的 EditText 同样是 idEntry 可解析的原生 view,
    // 但不在浏览器场景,不受该护栏影响。
    assertFalse(
      AutofillSearchOrUrlFieldPolicy.isBrowserChromeInput(
        isBrowser = false,
        hasHtmlInfo = false,
        idEntry = "edit_search",
        hasCredentialMarker = false
      )
    )
  }

  @Test fun browserNativeViewWithCredentialMarker_isNotBrowserChromeInput() {
    // 带凭证标记的节点保持原有识别流程,护栏不做额外拦截。
    assertFalse(
      AutofillSearchOrUrlFieldPolicy.isBrowserChromeInput(
        isBrowser = true,
        hasHtmlInfo = false,
        idEntry = "login_account",
        hasCredentialMarker = true
      )
    )
  }
}
