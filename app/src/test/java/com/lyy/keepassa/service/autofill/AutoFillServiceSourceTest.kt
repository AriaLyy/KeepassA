/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFillServiceSourceTest {

  @Test fun unlockedFallbackSearchPromptUsesSearchPresentationInsteadOfAuthPresentation() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/AutoFillService.kt").readText()
    val method = source.substringAfter("private fun openFallbackSearchPrompt(")
      .substringBefore("\n  /**\n   * 启动数据库验证界面或数据为空时的匹配界面")

    assertFalse(method.contains("newAuthResponse"))
    assertTrue(method.contains("newSearchResponse"))
  }

  @Test fun unlockedSearchFlowStoresBrowserMetadataBeforeOpeningSearch() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/AutoFillService.kt").readText()
    val noMatchedEntryBlock = source.substringAfter("// 没有匹配的数据，进入搜索界面")
      .substringBefore("val response =")

    assertTrue(noMatchedEntryBlock.contains("AutofillBrowserAuthContextStore.remember("))
    assertTrue(noMatchedEntryBlock.contains("metadata = autoFillFields"))
    assertTrue(noMatchedEntryBlock.indexOf("AutofillBrowserAuthContextStore.remember(") <
      noMatchedEntryBlock.indexOf("openSearchActivity("))
  }

  @Test fun fallbackAuthPromptUsesDatasetAuthenticationWhenBrowserStrategyRequiresVisibleDataset() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/AutoFillService.kt").readText()
    val method = source.substringAfter("private fun openFallbackAuthPrompt(")
      .substringBefore("\n  private fun openFallbackSearchPrompt(")

    assertTrue(method.contains("browserStrategy.useDatasetAuthenticationForFallbackAuthPrompt"))
    assertTrue(method.contains("AutoFillHelper.newDatasetAuthResponse"))
    assertTrue(method.contains("AutoFillHelper.newAuthResponse"))
  }

  @Test fun fallbackSearchPromptUsesDatasetAuthenticationWhenBrowserStrategyRequiresVisibleDataset() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/AutoFillService.kt").readText()
    val method = source.substringAfter("private fun openFallbackSearchPrompt(")
      .substringBefore("\n  /**\n   * 启动数据库验证界面或数据为空时的匹配界面")

    assertTrue(method.contains("browserStrategy.useDatasetAuthenticationForFallbackSearchPrompt"))
    assertTrue(method.contains("AutoFillHelper.newDatasetSearchResponse"))
    assertTrue(method.contains("AutoFillHelper.newSearchResponse"))
  }

  @Test fun automaticRequestsOnEvidenceBrowsers_doNotPromptOnUnmarkedFields() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/AutoFillService.kt").readText()

    assertTrue(source.contains("AutofillFallbackFieldPolicy.allowUnmarkedFieldPrompts("))
    // 聚焦的网页输入框自己没有凭证证据时不弹,判定必须早于兜底和认证分支
    val focusGuard = source.indexOf("AutofillFocusedFieldPolicy.shouldIgnoreUnclassifiedWebInput(")
    assertTrue(focusGuard > 0)
    assertTrue(focusGuard < source.indexOf("resolveFallbackAuthPromptId("))
    // requestFocusedId 兜底与单字段兜底都受同一个开关控制
    assertTrue(
      source.contains(
        "strategyAllowsRequestFocusedIdFallback =\n" +
          "          browserStrategy.allowRequestFocusedIdFallback && allowUnmarkedFieldPrompts"
      )
    )
    assertTrue(source.contains("if (!needAuth && allowUnmarkedFieldPrompts) {"))
  }

  @Test fun manualRequestDetectionUsesBitwiseFlagCheck() {
    // Chrome 实测下发的手动请求 flags = 129(FLAG_MANUAL_REQUEST|0x80),
    // 相等比较会把手动手请求误判成自动请求
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/AutoFillService.kt").readText()

    assertTrue(
      source.contains("request.flags and FillRequest.FLAG_MANUAL_REQUEST != 0")
    )
    assertFalse(
      source.contains("request.flags == FillRequest.FLAG_MANUAL_REQUEST")
    )
  }
}
