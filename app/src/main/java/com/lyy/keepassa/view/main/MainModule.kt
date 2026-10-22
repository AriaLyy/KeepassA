/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.main

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.view.View
import android.view.ViewAnimationUtils
import androidx.core.animation.doOnCancel
import androidx.core.animation.doOnEnd
import androidx.core.animation.doOnStart
import androidx.lifecycle.liveData
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import androidx.vectordrawable.graphics.drawable.VectorDrawableCompat
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.ActivityUtils
import com.blankj.utilcode.util.ScreenUtils
import com.google.firebase.Firebase
import com.google.firebase.crashlytics.crashlytics
import com.lahm.library.EasyProtectorLib
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseModule
import com.lyy.keepassa.databinding.ActivityMainBinding
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.util.InterpolatorConstance
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.isDestroyed
import com.lyy.keepassa.view.main.chain.AutoFillPermissionsChain
import com.lyy.keepassa.view.main.chain.BrowserAutofillPermissionsChain
import com.lyy.keepassa.view.main.chain.DevBirthdayChain
import com.lyy.keepassa.view.main.chain.DialogChain
import com.lyy.keepassa.view.main.chain.DonateChain
import com.lyy.keepassa.view.main.chain.IMainDialogInterceptor
import com.lyy.keepassa.view.main.chain.NotifyPermissionsChain
import com.lyy.keepassa.view.main.chain.ReviewChain
import com.lyy.keepassa.view.main.chain.TipChain
import com.lyy.keepassa.view.main.chain.ThemeGuideChain
import com.lyy.keepassa.view.main.chain.VersionLogChain
import com.lyy.keepassa.widget.BubbleTextView
import com.lyy.keepassa.widget.BubbleTextView.OnIconClickListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.math.max

class MainModule : BaseModule() {

  override fun onCleared() {
    super.onCleared()
  }

  fun startRevealAnim(binding: ActivityMainBinding) {
    if (binding.root.isDestroyed()){
      Timber.e("root view is destroy")
      return
    }
    val screenWidth = ScreenUtils.getScreenWidth()
    val screenHeight = ScreenUtils.getScreenHeight()
    // 屏幕尺寸拿不到时（多窗口/初始化时序），reveal 的起止半径都会是 0，
    // root 会被裁成一个看不见的圆 → 白屏。直接跳过动画并保证可见。
    if (screenWidth <= 0 || screenHeight <= 0) {
      Timber.e("reveal skip: invalid screen ${screenWidth}x${screenHeight}")
      binding.root.alpha = 1f
      finishPreHomeActivities()
      return
    }
    val vAnim = AnimatorSet()
    val revealAnimal = ViewAnimationUtils.createCircularReveal(
      binding.root,
      screenWidth / 2,
      screenHeight / 2,
      0.toFloat(),
      max(screenWidth.toFloat(), screenHeight.toFloat())
    )

    val contentAnim2 = ObjectAnimator.ofFloat(binding.root, View.ALPHA, 0f, 1f)

    vAnim.duration = 400
    vAnim.doOnStart {
      binding.root.alpha = 0f
    }
    vAnim.doOnEnd {
      Timber.d("reveal end")
      finishPreHomeActivities()
    }
    // 400ms 内窗口被遮挡/切后台，AnimatorSet 会走 cancel 而不是 end：
    // alpha 停在 doOnStart 设的 0f，首页就永久白屏（只有 doOnEnd 会把它带回 1）
    vAnim.doOnCancel {
      Timber.e("reveal CANCEL: restore alpha")
      binding.root.alpha = 1f
      finishPreHomeActivities()
    }
    vAnim.playTogether(revealAnimal, contentAnim2)
    vAnim.interpolator = InterpolatorConstance.easeInCubic
    vAnim.start()
  }

  /**
   * 首页揭示完成后收尾：关掉解锁链路上的前置页（Launcher/快捷解锁/建库/历史）
   */
  private fun finishPreHomeActivities() {
    ActivityUtils.getActivityList().forEach {
      if (KpaUtil.isHomeActivity(it)) {
        ActivityUtils.finishActivity(it)
      }
    }
  }

  fun getAddIcon(): VectorDrawableCompat? {
    return ResUtil.getSvgIcon(R.drawable.ic_add_24px, R.color.color_FFFFFF)
  }

  /**
   * 安全级别对话框
   * root 红色，提示危险
   */
  fun setEcoIcon(
    cxt: Context,
    btText: BubbleTextView
  ) {
    val needCheckEnv = PreferenceManager.getDefaultSharedPreferences(cxt)
      .getBoolean(cxt.resources.getString(R.string.set_key_need_root_check), true)
    if (!needCheckEnv) {
      btText.clearIcon(BubbleTextView.LOCATION_RIGHT)
      return
    }

    var vector = ResUtil.getSvgIcon(R.drawable.ic_eco, R.color.green)
    var msg = cxt.getString(R.string.hint_security_green)
    if (EasyProtectorLib.checkIsRoot()) {
      vector = ResUtil.getSvgIcon(R.drawable.ic_eco, R.color.red)
      msg = cxt.getString(R.string.hint_security_red)
    } else if (EasyProtectorLib.checkIsRunningInEmulator(cxt) {
//          BuglyLog.d(TAG, it)
      }) {
      vector = ResUtil.getSvgIcon(R.drawable.ic_eco, R.color.yellow)
      msg = cxt.getString(R.string.hint_security_yellow)
    }
    btText.setEndIcon(vector!!)
    btText.setOnIconClickListener(object : OnIconClickListener {
      override fun onClick(
        view: BubbleTextView,
        index: Int
      ) {
        if (index == 2) {
          Routerfit.create(DialogRouter::class.java).showMsgDialog(
            msgContent = msg,
            showCancelBt = false,
            msgTitleEndIcon = vector
          )
        }
      }
    })
  }

  fun showInfoDialog(activity: MainActivity) {

    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        delay(600)
      }
      val list = arrayListOf<IMainDialogInterceptor>().apply {
        add(VersionLogChain())
        add(ThemeGuideChain())
        // 每日提示：一天最多一条，排在一次性引导之后，优先级高于生日/捐赠/评分
        add(TipChain())
        add(DevBirthdayChain())
        add(DonateChain())
        add(ReviewChain())
        add(NotifyPermissionsChain())
        add(AutoFillPermissionsChain())
        add(BrowserAutofillPermissionsChain())
      }
      DialogChain(activity, list, 0).proceed(activity)

    }
  }

  /**
   * 检查是否有记录
   */
  fun checkHasHistoryRecord() = liveData {
    BaseApp.dbRecord?.let {
      if (BaseApp.dbRecord == null || it.localDbUri.isEmpty()) {
        emit(false)
        return@liveData
      }
      val b = withContext(Dispatchers.IO) {
        val dao = BaseApp.appDatabase.entryRecordDao()
        dao.hasRecord(it.localDbUri) > 0
      }
      emit(b)
    }

  }
}
