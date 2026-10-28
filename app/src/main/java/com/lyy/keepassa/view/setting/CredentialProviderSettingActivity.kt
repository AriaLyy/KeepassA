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
import androidx.core.view.updateLayoutParams
import com.alibaba.android.arouter.facade.annotation.Route
import com.arialyy.frame.router.Routerfit
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.databinding.ActivitySettingBinding
import com.lyy.keepassa.router.FragmentRouter
import com.lyy.keepassa.util.handleBottomEdge

/**
 * 系统「密码、通行密钥和自动填充」里 KeepassA 的设置入口（credential_provider.xml 指向这里）。
 *
 * 不复用 [SettingActivity] 有两个原因：它的 type 取自 intent extra，exported 之后外部传
 * KEY_TYPE=0 就能直达数据库设置页；而它继承的解锁校验会把锁着库的用户挡在门外，
 * 偏偏「关掉凭据提供方」这个操作在锁库状态下也必须点得到。
 */
@Route(path = "/setting/credentialProvider")
class CredentialProviderSettingActivity : BaseActivity<ActivitySettingBinding>() {

  override fun setLayoutId(): Int = R.layout.activity_setting

  override fun onPreInit(): Boolean = true

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    toolbar.title = getString(R.string.app_setting)
    if (savedInstanceState == null) {
      supportFragmentManager.beginTransaction()
        .replace(
          R.id.content,
          Routerfit.create(FragmentRouter::class.java)
            .getAppSettingFragment(getString(R.string.set_key_credential_provider_switch))
        )
        .commitAllowingStateLoss()
    }
    binding.root.handleBottomEdge { view, i ->
      view.updateLayoutParams<FrameLayout.LayoutParams> {
        bottomMargin = i
      }
    }
  }
}
