package com.lyy.keepassa.util

import androidx.core.view.animation.PathInterpolatorCompat

object InterpolatorConstance {
    val easeOutCubic = PathInterpolatorCompat.create(0.33f, 1f, 0.68f, 1f)
    val easeInCubic = PathInterpolatorCompat.create(0.32f, 0f, 0.67f, 0f)

    /** 过冲回弹：控制点 y 超出 1，落地时小幅弹一下 */
    val spring = PathInterpolatorCompat.create(0.34f, 1.45f, 0.5f, 1f)
}