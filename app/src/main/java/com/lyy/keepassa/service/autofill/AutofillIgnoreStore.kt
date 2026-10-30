/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */

package com.lyy.keepassa.service.autofill

import com.lyy.keepassa.util.CommonKVStorage

/**
 * 自动填充忽略列表：用户在填充弹窗中选择"忽略此应用"后，
 * 该应用不再触发任何自动填充（填充与保存提示都直接返回空响应）
 */
object AutofillIgnoreStore {
  private const val KEY_IGNORED_PKGS = "autofill_ignored_pkgs"

  fun isIgnored(pkg: String): Boolean = all().contains(pkg)

  fun ignore(pkg: String) {
    val cur = all().toMutableSet()
    if (cur.add(pkg)) {
      CommonKVStorage.put(KEY_IGNORED_PKGS, cur)
    }
  }

  fun unIgnore(pkg: String) {
    val cur = all().toMutableSet()
    if (cur.remove(pkg)) {
      CommonKVStorage.put(KEY_IGNORED_PKGS, cur)
    }
  }

  fun all(): Set<String> = CommonKVStorage.getStringSet(KEY_IGNORED_PKGS, emptySet())
}
