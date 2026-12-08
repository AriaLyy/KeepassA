/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import android.view.autofill.AutofillId

internal object AutofillSearchOrUrlFieldPolicy {

  /**
   * 当被分类的字段全部是搜索/URL 栏时,无视填充。原实现里只在 Mi Browser 上启用,但
   * 其它浏览器(Chromium 系/Edge 等)同样会出现 URL 栏被识别成 username 的场景,因此
   * 这里改成对所有浏览器统一生效。
   */
  fun shouldIgnoreClassifiedFields(
    classifiedIds: Set<AutofillId>,
    searchOrUrlIds: Set<AutofillId>
  ): Boolean {
    return classifiedIds.isNotEmpty() &&
      searchOrUrlIds.isNotEmpty() &&
      classifiedIds.all(searchOrUrlIds::contains)
  }

  /**
   * 是否是浏览器自带的输入控件(omnibox/首页搜索框/站内直达搜索条)。
   *
   * 这类控件是浏览器的原生 view,resource id 可被系统解析,所以 idEntry 非空;
   * 而网页字段即使被 Chromium 剥光 inputType/hint/htmlInfo(裸 EditText 模式),
   * 也是 virtual view,idEntry 恒为 null。因此浏览器场景下
   * "无 htmlInfo + idEntry 非空 + 身上无任何凭证标记"的节点只可能是浏览器自带
   * 输入框:不能识别成凭证字段,也不能作为填充/解锁弹窗的锚点,否则聚焦搜索框时
   * 会弹自动填充。
   */
  fun isBrowserChromeInput(
    isBrowser: Boolean,
    hasHtmlInfo: Boolean,
    idEntry: String?,
    hasCredentialMarker: Boolean
  ): Boolean {
    if (!isBrowser) {
      return false
    }
    if (hasHtmlInfo) {
      return false
    }
    if (idEntry.isNullOrBlank()) {
      return false
    }
    return !hasCredentialMarker
  }
}
