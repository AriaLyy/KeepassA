/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.setting

import android.os.Bundle
import android.widget.FrameLayout
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.preference.PreferenceFragmentCompat
import com.alibaba.android.arouter.facade.annotation.Autowired
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.arialyy.frame.router.Routerfit
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.databinding.ActivitySettingBinding
import com.lyy.keepassa.router.FragmentRouter
import com.lyy.keepassa.util.handleBottomEdge
import com.lyy.keepassa.widget.toPx

@Route(path = "/setting/app")
class SettingActivity : BaseActivity<ActivitySettingBinding>() {

  companion object {
    // 设置类型
    const val KEY_TYPE = "KEY_TYPE"

    // 数据库设置
    const val TYPE_DB = 0

    // 应用设置
    const val TYPE_APP = 1

    // 用户界面设置（每日提示「去设置」等场景直达嵌套页）
    const val TYPE_UI = 2
  }

  @Autowired(name = KEY_TYPE)
  @JvmField
  var type = TYPE_APP

  @Autowired(name = "scrollKey")
  @JvmField
  var scrollKey: String? = null

  private val appFm: PreferenceFragmentCompat by lazy {
    Routerfit.create(FragmentRouter::class.java).getAppSettingFragment(scrollKey = scrollKey)
  }

  private val uiFm: PreferenceFragmentCompat by lazy {
    Routerfit.create(FragmentRouter::class.java).getUiSettingFragment(scrollKey = scrollKey)
  }

  private val dbFm: PreferenceFragmentCompat by lazy {
    Routerfit.create(FragmentRouter::class.java).getDbSettingFragment()
  }

  override fun setLayoutId(): Int {
    return R.layout.activity_setting
  }

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    ARouter.getInstance().inject(this)
    val title: String
    val fragment: PreferenceFragmentCompat
    when (type) {
      TYPE_DB -> {
        title = getString(R.string.db_setting)
        fragment = dbFm
      }
      TYPE_UI -> {
        title = getString(R.string.ui_setting)
        fragment = uiFm
      }
      else -> {
        title = getString(R.string.app_setting)
        fragment = appFm
      }
    }
    toolbar.title = title
    if (savedInstanceState == null) {
      supportFragmentManager.beginTransaction()
        .replace(R.id.content, fragment)
        .commitAllowingStateLoss()
    }
    handleEdge2Edge()
  }


  private fun handleEdge2Edge(){
    binding.root.handleBottomEdge { view, i ->
      view.updateLayoutParams<FrameLayout.LayoutParams> {
        bottomMargin = i
      }
    }
  }
}

