/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

class StructureParserSourceTest {

  @Test fun browserNativeEditTextClassificationSkipsSearchOrUrlFields() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/StructureParser.kt").readText()

    assertTrue(
      "Browser native EditText classification must not treat address/search fields as username fields.",
      source.contains(
        "browserStrategy.shouldClassifyNativeEditTextVirtualNodes &&\n" +
          "        classIsEditText(className) &&\n" +
          "        !isLikelySearchOrUrlField(viewNode) &&\n" +
          "        !isBrowserChromeInput(viewNode)"
      )
    )
    // 浏览器原生控件(omnibox/首页搜索框)也不允许进入表单字段推断候选,
    // 否则聚焦搜索框时会被位置推断当成 username 弹自动填充。
    assertTrue(
      "Browser form field candidates must exclude browser chrome inputs.",
      source.contains(
        "if (isLikelySearchOrUrlField(viewNode) || isBrowserChromeInput(viewNode)) {\n" +
          "      return\n" +
          "    }"
      )
    )
    // 解锁弹窗锚点不能落在浏览器原生控件上(聚焦搜索框时不再弹解锁/填充 UI)。
    assertTrue(
      "Auth prompt fallback must not anchor on browser chrome inputs.",
      source.contains(
        "if (isLikelySearchOrUrlField(viewNode) || isBrowserChromeInput(viewNode)) {\n" +
          "      searchOrUrlAutoFillIds.add(autofillId)\n" +
          "      return\n" +
          "    }"
      )
    )
    // TOTP 兜底同样不能识别浏览器原生控件。
    assertTrue(
      "TOTP fallback must not classify browser chrome inputs.",
      source.contains("isLikelySearchOrUrlField(f) || isPassword(f) || isBrowserChromeInput(f)")
    )
  }

  @Test fun strictWebEvidence_onlyClassifiesWebFieldsWithEvidence() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/StructureParser.kt").readText()

    // 手动请求 / 原生 App / 没启用证据要求的浏览器保持原有兜底
    assertTrue(
      "Unmarked web fields must stay allowed for manual requests and native apps.",
      source.contains(
        "allowUnmarkedWebFields = isManual ||\n" +
          "      !browserStrategy.isBrowser ||\n" +
          "      !browserStrategy.requireCredentialEvidence"
      )
    )
    // 自动请求下没有证据的字段不再当解锁/搜索弹窗的锚点
    assertTrue(
      "Auth prompt anchor must be skipped when unmarked web fields are not allowed.",
      source.contains(
        "if (!allowUnmarkedWebFields) {\n" +
          "      return\n" +
          "    }\n" +
          "    if (!isAuthPromptFallbackCandidate(viewNode))"
      )
    )
    // "非密码即账号"的兜底只在允许无标记字段时生效
    assertTrue(
      "The not-password-means-username fallback must be gated.",
      source.contains("if ((allowUnmarkedWebFields && !isPassword(f))")
    )
    // TOTP 的两条兜底信号(已输入 4-8 位数字、聚焦且带 placeholder)同样受控
    assertTrue(
      "Focused unmarked input must not be guessed as TOTP under strict evidence.",
      source.contains(
        "if (browserStrategy.isBrowser && allowUnmarkedWebFields && isFocusedUnmarkedBrowserInput(f))"
      )
    )
    assertTrue(
      "Digit content must not be guessed as TOTP for HTML-described fields under strict evidence.",
      source.contains(
        "if (browserStrategy.isBrowser && (f.htmlInfo == null || allowUnmarkedWebFields) &&\n" +
          "      isLikelyTotpByContent(f)"
      )
    )
    // 按位置硬猜账号/密码只在字段被剥光 HTML 属性时保留
    assertTrue(
      "Position inference must be skipped for HTML-described fields under strict evidence.",
      source.contains(
        "if (!AutofillBrowserFormFieldPolicy.shouldInferByPosition(candidates, allowUnmarkedWebFields))"
      )
    )
    // 已确认密码框时补推账号框,必须排在按位置推断和 TOTP 消解之前
    assertTrue(
      "Username inference for a known password must run before position inference.",
      source.contains(
        "applyUsernameInferenceForKnownPassword()\n" +
          "    applyBrowserFallbackCredentialFields()\n" +
          "    applyTotpDisambiguation()"
      )
    )
    assertTrue(source.contains("AutofillBrowserFormFieldPolicy.inferUsernameAbovePassword("))
  }

  @Test fun totpDisambiguationPrefersSpecificTokensOverGenericCode() {
    val source = File("src/main/java/com/lyy/keepassa/service/autofill/StructureParser.kt").readText()

    assertTrue(
      "TOTP disambiguation must be invoked after browser fallback and before the empty-passField check.",
      source.contains("applyBrowserFallbackCredentialFields()\n    applyTotpDisambiguation()")
    )
    assertTrue(
      "TOTP disambiguation must be a no-op when there is only one candidate.",
      source.contains("if (totpFields.size <= 1) return")
    )
    assertTrue(
      "Specific TOTP tokens must include 两步验证 / 二次验证 / 动态码 / 动态密码 / 一次性密码.",
      source.contains("\"两步验证\", \"二次验证\", \"动态码\", \"动态密码\", \"一次性密码\"")
    )
    assertTrue(
      "Specific English TOTP tokens must include otp / totp / 2fa / mfa / authenticator / onetimecode / twostep / twofactor.",
      source.contains("\"otp\", \"totp\", \"2fa\", \"mfa\", \"authenticator\", \"onetimecode\", \"twostep\", \"twofactor\"")
    )
    assertTrue(
      "Generic TOTP candidates must be removed from autoFillFields so they are not filled.",
      source.contains("autoFillFields.removeField(autofillId, AutofillTotpFieldPolicy.AUTOFILL_HINT_TOTP)")
    )
  }
}
