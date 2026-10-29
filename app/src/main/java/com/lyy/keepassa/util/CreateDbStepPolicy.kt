/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

/**
 * 建库流程「上一步」的纯决策层。
 *
 * 背景：第二步的视图状态与 Activity 字段可能失步（进程回收重建、onPreInit
 * 跳过 initData 等），上一步按钮可见而 secondFragment 引用已丢，历史上
 * upFragment 里 !! 直接 NPE（Crashlytics 088680ab）。这里收成纯函数，
 * 不依赖任何 Android 类，JVM 单测可穷举。
 */
object CreateDbStepPolicy {

  enum class UpAction {
    /** secondFragment 还在：走共享元素动画返回第一步 */
    ANIMATE_BACK,

    /** secondFragment 已丢（重建后）：内容已是第一步，只归位按钮状态，不做动画 */
    RESET_TO_FIRST
  }

  fun resolveUp(hasSecondFragment: Boolean): UpAction {
    return if (hasSecondFragment) UpAction.ANIMATE_BACK else UpAction.RESET_TO_FIRST
  }
}
