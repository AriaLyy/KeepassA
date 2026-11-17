/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.detail

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 群组详情页 binding 为 null（帧库异步填充未完成，Android 16 高发）时
 * 不得执行 loadData——loadData 第一行就是 binding.kpaToolbar，必 NPE。
 * c44683be 的旧守卫把 null 分支也导去了 loadData（96ede961，lastSeen 3.3.0）。
 */
class GroupDetailBindingNullGuardSourceTest {

  private fun onCreateBody(): String {
    val source = File("src/main/java/com/lyy/keepassa/view/detail/GroupDetailActivity.kt").readText()
    return source.substringAfter("override fun onCreate(savedInstanceState: Bundle?) {")
      .substringBefore("override fun initData")
  }

  @Test fun bindingNullHasStandaloneGuardBeforeLoadData() {
    val body = onCreateBody()
    val nullIdx = body.indexOf("if (bind == null)")
    val loadIdx = body.indexOf("loadData()")

    assertTrue("onCreate 缺少独立的 bind == null 守卫", nullIdx in 0 until loadIdx)

    val guardBlock = body.substring(nullIdx, body.indexOf('}', nullIdx))
    assertFalse("bind == null 分支不得调用 loadData", guardBlock.contains("loadData"))
    assertTrue("bind == null 分支必须直接返回", guardBlock.contains("return"))
  }
}
