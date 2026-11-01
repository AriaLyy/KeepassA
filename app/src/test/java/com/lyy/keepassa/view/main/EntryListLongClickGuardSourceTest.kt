/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.main

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 条目列表长按回调必须先做边界守卫。列表清空/刷新后 RecyclerView 仍可能
 * 派发带 NO_POSITION(-1) 的长按事件，裸取 module.entryData[position] 会
 * IndexOutOfBoundsException（Crashlytics 778813b6）。单击回调同款守卫已存在。
 */
class EntryListLongClickGuardSourceTest {

  private fun longClickLambda(): String {
    val source = File("src/main/java/com/lyy/keepassa/view/main/EntryListFragment.kt").readText()
    return source.substringAfter(".setOnItemLongClickListener { _, position, v ->")
      .substringBefore("true\n      }")
  }

  @Test fun longClickGuardsPositionBeforeIndexedAccess() {
    val lambda = longClickLambda()
    val guard = lambda.indexOf("position < 0")
    val access = lambda.indexOf("module.entryData[position]")

    assertTrue("长按回调缺少 position 边界守卫", guard in 0 until access)
    assertTrue(
      "守卫分支必须消费前返回 false",
      lambda.indexOf("return@setOnItemLongClickListener false") in 0 until access
    )
  }
}
