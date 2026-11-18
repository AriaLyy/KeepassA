/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.setting

import android.os.Bundle
import android.view.View
import android.view.animation.Animation
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.lifecycleScope
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceGroup.PreferencePositionCallback
import androidx.preference.PreferenceManager
import androidx.preference.SwitchPreference
import androidx.recyclerview.widget.RecyclerView
import com.alibaba.android.arouter.facade.annotation.Autowired
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.arialyy.frame.core.AbsFrame
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.ReflectUtils
import com.lyy.keepassa.R
import com.lyy.keepassa.R.string
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.event.CheckEnvEvent
import com.lyy.keepassa.event.ShowTOTPEvent
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.util.BarUtil
import com.lyy.keepassa.util.LauncherIconManager
import com.lyy.keepassa.util.ThemeUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.greenrobot.eventbus.EventBus
import timber.log.Timber

/**
 * @Author laoyuyu
 * @Description ui setting
 * @Date 2020/11/25
 **/
@Route(path = "/setting/uiFm")
class UISettingFragment : PreferenceFragmentCompat() {
  private var isHighlighted = false

  @Autowired(name = "scrollKey")
  @JvmField
  var scrollKey: String? = null

  override fun onCreatePreferences(
    savedInstanceState: Bundle?,
    rootKey: String?
  ) {
    setPreferencesFromResource(R.xml.ui_setting, rootKey)
    ARouter.getInstance().inject(this)
    handleEnvCheck()
    handleShowStatusBar()
    handleShowMainTotpTab()
    handleThemStyle()
    handleThemePkg()
    handleLauncherIcon()
    handleTip()
  }

  /** mList 要到 onCreateView 才赋值，放 onCreatePreferences 里反射拿到的是 null */
  override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
    super.onViewCreated(view, savedInstanceState)
    scrollToKey()
  }

  override fun onResume() {
    super.onResume()
    // 图标选择弹层关闭后本页不重建，回来时刷新当前图标摘要
    findPreference<Preference>(getString(R.string.set_key_launcher_icon))?.summary =
      getString(LauncherIconManager.currentIcon(requireContext()).nameRes)
  }

  override fun onCreateAnimation(
    transit: Int,
    enter: Boolean,
    nextAnim: Int
  ): Animation? {
    // clear anim
    return null
  }

  private fun handleTip() {
    val lp = findPreference<Preference>(ResUtil.getString(R.string.set_key_tip_of_day))
    lp?.setOnPreferenceClickListener {
      Routerfit.create(DialogRouter::class.java).showTipDialog()
      return@setOnPreferenceClickListener true
    }
  }

  /**
   * handle theme style
   */
  private fun handleThemStyle() {
    val lp = findPreference<ListPreference>(ResUtil.getString(R.string.set_key_theme_style))
    val summaryArray =
      requireContext().resources.getStringArray(R.array.sek_ley_theme_style_entries)
    val mode = PreferenceManager.getDefaultSharedPreferences(requireContext())
      .getString(getString(string.set_key_theme_style), "0")!!.toInt()

    lp?.summary = summaryArray[mode]

    lp?.setOnPreferenceChangeListener { _, newValue ->
      val index = newValue.toString().toInt()
      lp.summary = summaryArray[index]
      when (index) {
        0 -> {
          AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
        1 -> {
          AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        }
        2 -> {
          AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
      }

      return@setOnPreferenceChangeListener true
    }
  }

  /**
   * handle theme package（应用内切换主题图片与色板）
   */
  private fun handleThemePkg() {
    val pre = findPreference<Preference>(getString(R.string.set_key_theme_pkg))
    pre?.summary = getString(ThemeUtil.current(requireContext()).nameRes)
    pre?.setOnPreferenceClickListener {
      Routerfit.create(DialogRouter::class.java).showThemePickerDialog()
      return@setOnPreferenceClickListener true
    }
  }

  /**
   * handle launcher icon（图标与主题解耦，独立选择桌面与应用内图标）
   */
  private fun handleLauncherIcon() {
    val pre = findPreference<Preference>(getString(R.string.set_key_launcher_icon))
    pre?.summary = getString(LauncherIconManager.currentIcon(requireContext()).nameRes)
    pre?.setOnPreferenceClickListener {
      Routerfit.create(DialogRouter::class.java).showIconPickerDialog()
      return@setOnPreferenceClickListener true
    }
  }

  private fun handleShowMainTotpTab() {
    val sw = findPreference<SwitchPreference>(getString(R.string.set_key_main_show_totp_tab))
    sw?.setOnPreferenceChangeListener { _, newValue ->
      EventBus.getDefault().post(ShowTOTPEvent(newValue as Boolean))
      return@setOnPreferenceChangeListener true
    }
  }

  /**
   * handle status bar show or hide
   */
  private fun handleShowStatusBar() {
    val sw = findPreference<SwitchPreference>(getString(R.string.set_key_show_state_bar))
    sw?.isChecked = BarUtil.statusBarIsVisible(requireActivity().window)

    sw?.setOnPreferenceChangeListener { _, newValue ->
      BaseActivity.showStatusBar = newValue as Boolean
      for (ac in AbsFrame.getInstance().activityStack) {
        BarUtil.showStatusBar(ac, BaseActivity.showStatusBar)
      }
      return@setOnPreferenceChangeListener true
    }
  }

  /**
   * handle operating env check
   */
  private fun handleEnvCheck() {
    findPreference<SwitchPreference>(getString(R.string.set_key_need_root_check))?.setOnPreferenceChangeListener { _, _ ->
      GlobalScope.launch(Dispatchers.IO) {
        delay(200)
        EventBus.getDefault()
          .post(CheckEnvEvent())
      }

      return@setOnPreferenceChangeListener true
    }
  }

  /**
   * 「去设置」直达：滚动到 scrollKey 对应的设置项并短暂高亮
   */
  private fun scrollToKey() {
    if (!scrollKey.isNullOrEmpty() && !isHighlighted) {
      try {
        val mList = ReflectUtils.reflect(this).field("mList").get<RecyclerView>()
        val adapter = mList.adapter
        val position =
          (adapter as PreferencePositionCallback).getPreferenceAdapterPosition(scrollKey!!)
        Timber.d("postiion = $position, key = $scrollKey")
        isHighlighted = true
        lifecycleScope.launch(Dispatchers.IO) {
          delay(200)
          withContext(Dispatchers.Main) {
            mList.scrollToPosition(position)
            val v = mList.layoutManager?.findViewByPosition(position)
            v?.let {
              itemViewAnim(v)
            }
          }
        }
      } catch (e: Exception) {
        Timber.e(e)
      }
    }
  }

  private suspend fun itemViewAnim(view: View) {
    withContext(Dispatchers.Main) {
      view.setBackgroundColor(ThemeUtil.brandShellStrong(requireContext()))
    }
    withContext(Dispatchers.IO) {
      delay(2000)
    }
    view.setBackgroundColor(ResUtil.getColor(R.color.entry_card_bg))
  }
}