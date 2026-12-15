/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

internal object AutofillFocusedFieldPolicy {

  /**
   * 证据策略下,用户聚焦的是一个没有任何凭证证据的网页输入框时,不弹自动填充 UI。
   *
   * 页面别处有登录表单(账号/密码框已被识别)时,点昵称、留言这类无关输入框原本也会
   * 因为"页面上存在凭证字段"而弹出条目列表;弹窗锚在用户点的那个输入框上,所以以
   * 聚焦的字段本身为准来决定弹不弹。没有 HTML 属性描述的字段(浏览器被剥光元数据的
   * 场景)无法判断,不在此列。
   */
  fun shouldIgnoreUnclassifiedWebInput(
    strictWebEvidence: Boolean,
    focusedIdIsWebInput: Boolean,
    focusedIdIsClassified: Boolean
  ): Boolean {
    return strictWebEvidence && focusedIdIsWebInput && !focusedIdIsClassified
  }
}
