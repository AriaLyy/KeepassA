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

class AutofillWebCredentialEvidencePolicyTest {

  @Test fun loginIdSemanticValues_areUserNameEvidence() {
    listOf("username", "email", "tel", "impp", "TEL", "Email", " tel ").forEach { token ->
      assertTrue("$token should be user name evidence", AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(listOf(token)))
    }
  }

  @Test fun accountKeywords_areUserNameEvidence() {
    listOf(
      "user_name", "userId", "Username", "account", "loginid", "e-mail",
      "phone", "mobile", "账号", "账户", "用户", "邮箱", "手机", "电话"
    ).forEach { token ->
      assertTrue("$token should be user name evidence", AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(listOf(token)))
    }
  }

  @Test fun chromeHtmlAttributes_exposeUserNameEvidence() {
    // Chrome 下发的网页账号框属性:placeholder 进 label
    val tokens = listOf(
      "name", "login_field", "type", "text", "id", "c0", "label", "Enter your email",
      "computed-autofill-hints", "USERNAME", "visibility", "visible"
    )

    assertTrue(AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(tokens))
  }

  @Test fun ordinaryWebInputTokens_haveNoUserNameEvidence() {
    val ordinaryInputs = listOf(
      listOf<String?>("name", "q", "type", "text", "label", "Find something"),
      listOf<String?>("name", "c0", "type", "text", "label", "昵称"),
      listOf<String?>("type", "textarea", "label", "说点什么…"),
      listOf<String?>("type", "text", "label", "検索"),
      listOf<String?>("type", "number", "label", "数量")
    )

    ordinaryInputs.forEach { tokens ->
      assertFalse("$tokens should not be user name evidence", AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(tokens))
    }
  }

  @Test fun telIsExactMatchSoHotelIsNotEvidence() {
    assertFalse(AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(listOf("hotel", "customer", "retval")))
  }

  @Test fun emptyTokens_haveNoEvidence() {
    assertFalse(AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(listOf(null, "", "  ")))
    assertFalse(AutofillWebCredentialEvidencePolicy.hasUserNameEvidence(emptyList()))
    assertFalse(AutofillWebCredentialEvidencePolicy.hasPasswordEvidence(listOf(null, "", "  ")))
  }

  @Test fun passwordKeywords_arePasswordEvidence() {
    listOf(
      "password", "new-password", "current-password", "Password", "passwort",
      "passwd", "passcode", "pwd", "loginPwd", "密码", "请输入密码"
    ).forEach { token ->
      assertTrue("$token should be password evidence", AutofillWebCredentialEvidencePolicy.hasPasswordEvidence(listOf(token)))
    }
  }

  @Test fun shortPassIsNotPasswordEvidence() {
    listOf("bypass", "passenger", "passport", "pass", "昵称", "text").forEach { token ->
      assertFalse("$token should not be password evidence", AutofillWebCredentialEvidencePolicy.hasPasswordEvidence(listOf(token)))
    }
  }
}
