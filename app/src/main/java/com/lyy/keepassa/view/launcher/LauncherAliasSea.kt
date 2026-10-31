/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.launcher

/**
 * SEA 主题专属桌面入口。
 *
 * 用真实 Activity 而不是 activity-alias 实现：ColorOS 等 OEM 渲染系统闪屏时会把
 * alias 解析到 targetActivity、只认目标 Activity 的主题，alias 自带的主题被无视，
 * 闪屏永远是默认 elk；真实入口类自己的主题（Theme.Kpa.Sea.Splash）所有系统都读。
 *
 * 类名沿用组件名（LauncherIconManager 的映射与单测零改动），全部行为继承自
 * [LauncherActivity]，自身不承载逻辑。
 */
class LauncherAliasSea : LauncherActivity()
