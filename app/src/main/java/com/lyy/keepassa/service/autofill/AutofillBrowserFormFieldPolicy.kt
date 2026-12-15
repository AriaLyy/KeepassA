/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

internal enum class BrowserFormFieldRole {
  USERNAME,
  PASSWORD
}

internal data class BrowserFormFieldCandidate(
  val index: Int,
  val top: Int,
  val isFocused: Boolean,
  val isPassword: Boolean,
  val isSearchOrUrl: Boolean,
  /** 字段是否带 HTML 属性描述。带说明的网页字段能被精确识别(type=password 等),不需要靠猜 */
  val hasHtmlInfo: Boolean = true
)

internal object AutofillBrowserFormFieldPolicy {

  /**
   * 是否还值得按位置推断账号/密码。候选字段全部带 HTML 属性、却没有一个被识别成凭证
   * 字段时,说明页面上确实没有登录表单(密码框的 type=password 一定会被看到),再按位置
   * 硬猜只会把留言、昵称当成账号密码。
   */
  fun shouldInferByPosition(
    candidates: List<BrowserFormFieldCandidate>,
    allowUnmarkedWebFields: Boolean
  ): Boolean {
    return allowUnmarkedWebFields || candidates.any { !it.hasHtmlInfo }
  }

  fun inferCredentialRoles(
    candidates: List<BrowserFormFieldCandidate>
  ): Map<Int, BrowserFormFieldRole> {
    val fields = candidates
      .filterNot { it.isSearchOrUrl }
      .sortedWith(compareBy<BrowserFormFieldCandidate> { it.top }.thenBy { it.index })

    if (fields.size < 2) {
      return emptyMap()
    }

    val focusedField = fields.firstOrNull { it.isFocused }
    val passwordField = inferPasswordField(fields, focusedField) ?: return emptyMap()
    val usernameField = inferUsernameField(fields, focusedField, passwordField) ?: return emptyMap()
    if (usernameField.index == passwordField.index) {
      return emptyMap()
    }

    return mapOf(
      usernameField.index to BrowserFormFieldRole.USERNAME,
      passwordField.index to BrowserFormFieldRole.PASSWORD
    )
  }

  /**
   * 已经确认了密码框、但页面上没有任何带证据的账号框时,按登录表单的惯例布局,把密码框
   * 正上方最近的无标记文本框推断为账号框。找不到就返回 null,不硬凑。
   */
  fun inferUsernameAbovePassword(
    passwordTop: Int,
    candidates: List<BrowserFormFieldCandidate>
  ): Int? {
    return candidates
      .withIndex()
      .filter { (_, candidate) ->
        !candidate.isPassword && !candidate.isSearchOrUrl && candidate.top < passwordTop
      }
      .maxByOrNull { (_, candidate) -> candidate.top }
      ?.index
  }

  private fun inferPasswordField(
    fields: List<BrowserFormFieldCandidate>,
    focusedField: BrowserFormFieldCandidate?
  ): BrowserFormFieldCandidate? {
    if (focusedField?.isPassword == true) {
      return focusedField
    }
    if (focusedField != null) {
      fields.firstOrNull { it.isPassword && it.top >= focusedField.top }?.let {
        return it
      }
      fields.firstOrNull { it.top > focusedField.top }?.let {
        return it
      }
    }
    return fields.firstOrNull { it.isPassword } ?: fields.getOrNull(1)
  }

  private fun inferUsernameField(
    fields: List<BrowserFormFieldCandidate>,
    focusedField: BrowserFormFieldCandidate?,
    passwordField: BrowserFormFieldCandidate
  ): BrowserFormFieldCandidate? {
    if (focusedField != null && !focusedField.isPassword && focusedField.index != passwordField.index) {
      return focusedField
    }
    return fields
      .filter { it.index != passwordField.index && !it.isPassword }
      .lastOrNull { it.top <= passwordField.top }
      ?: fields.firstOrNull { it.index != passwordField.index }
  }
}
