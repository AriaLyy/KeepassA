/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.main.chain

import com.lyy.keepassa.base.KeyConstance
import com.lyy.keepassa.util.CommonKVStorage
import com.lyy.keepassa.util.isDestroy
import com.lyy.keepassa.view.main.ThemeGuideDialog
import timber.log.Timber

/**
 * 主题切换功能引导：只在用户第一次进首页时出一次，看过就写标记。
 * 排在 VersionLogChain 之后——升级当次先出更新日志，下次进首页再出这条引导。
 */
class ThemeGuideChain : IMainDialogInterceptor {

  override fun intercept(chain: DialogChain): MainDialogResponse {
    val activity = chain.activity
    if (activity.isDestroy()) {
      Timber.i("activity 已经销毁")
      return MainDialogResponse(MainDialogResponse.RESPONSE_BREAK)
    }
    if (CommonKVStorage.getBoolean(KeyConstance.KEY_THEME_GUIDE_SHOWN, false)) {
      return chain.proceed(activity)
    }
    CommonKVStorage.put(KeyConstance.KEY_THEME_GUIDE_SHOWN, true)
    ThemeGuideDialog().show()
    return MainDialogResponse(MainDialogResponse.RESPONSE_OK)
  }
}
