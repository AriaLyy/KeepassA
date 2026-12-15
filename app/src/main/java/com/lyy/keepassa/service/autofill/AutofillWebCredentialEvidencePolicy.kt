/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import java.util.Locale

/**
 * 浏览器网页输入框的"凭证证据"判定。
 *
 * 网页上任意一个 input/textarea 都会被下发给自动填充服务,单看"是个文本框"区分不出
 * 登录账号框和昵称、留言、站内搜索这些普通输入框。因此启用证据要求的浏览器
 * ([BrowserAutofillStrategy.requireCredentialEvidence])里,网页字段只有带上正向证据才算
 * 凭证字段;没有证据的字段不参与自动填充,只响应手动请求(长按输入框触发)。
 *
 * 证据来源(不区分大小写):autofillHints、resource id、placeholder,以及 htmlInfo 的全部
 * 属性名和属性值(name/type/id/label/autocomplete 等)。
 */
internal object AutofillWebCredentialEvidencePolicy {

  /** type / autocomplete 这类语义值,要求整串相等,避免 tel 命中 hotel 之类的子串 */
  private val loginIdValues = setOf("username", "email", "tel", "impp")

  /** 账号类关键字,子串匹配 */
  private val userNameKeywords = listOf(
    "user",
    "account",
    "login",
    "email",
    "e-mail",
    "phone",
    "mobile",
    "账号",
    "账户",
    "户名",
    "用户",
    "邮箱",
    "手机",
    "电话"
  )

  /** 密码类关键字,子串匹配;故意不含过短的 pass,避免命中 bypass / passenger 之类 */
  private val passwordKeywords = listOf(
    "password",
    "passwort",
    "passwd",
    "passcode",
    "pwd",
    "密码"
  )

  fun hasUserNameEvidence(tokens: Collection<String?>): Boolean {
    return tokens.any(::isUserNameToken)
  }

  fun hasPasswordEvidence(tokens: Collection<String?>): Boolean {
    return tokens.any(::isPasswordToken)
  }

  private fun isUserNameToken(value: String?): Boolean {
    val lower = normalize(value) ?: return false
    return lower in loginIdValues || userNameKeywords.any { lower.contains(it) }
  }

  private fun isPasswordToken(value: String?): Boolean {
    val lower = normalize(value) ?: return false
    return passwordKeywords.any { lower.contains(it) }
  }

  private fun normalize(value: String?): String? {
    return value?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() }
  }
}
