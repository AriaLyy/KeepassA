/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.base

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.util.Pair
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.widget.Toolbar
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.databinding.ViewDataBinding
import com.arialyy.frame.core.AbsActivity
import com.arialyy.frame.util.ReflectionUtil
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.AppUtils
import com.blankj.utilcode.util.ScreenUtils
import com.gyf.immersionbar.ImmersionBar
import com.lyy.keepassa.R
import com.lyy.keepassa.util.AutoLockDbUtil
import com.lyy.keepassa.util.ForegroundReturnLockAction
import com.lyy.keepassa.util.ForegroundReturnLockPlanner
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.KdbUtil.isNull
import com.lyy.keepassa.util.DbLockTrigger
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.LanguageUtil
import com.lyy.keepassa.util.ThemeUtil
import com.lyy.keepassa.util.handleTopEdge
import me.jessyan.autosize.AutoSizeConfig
import timber.log.Timber
import java.lang.reflect.Field

/**
 * Created by Lyy on 2016/9/27.
 */
abstract class BaseActivity<VB : ViewDataBinding> : AbsActivity<VB>() {

  protected lateinit var toolbar: Toolbar

  companion object {
    var showStatusBar = false
  }

  override fun initData(savedInstanceState: Bundle?) {
    try {
      toolbar = findViewById(R.id.kpa_toolbar)
      toolbar.setNavigationOnClickListener { finishAfterTransition() }
    } catch (e: Exception) {
      // Timber.w(e)
    }
  }

  override fun onPreInit(): Boolean {
    if (!KpaUtil.isHomeActivity(this)
      && (BaseApp.KDB.isNull() || BaseApp.dbRecord == null)
    ) {
      BaseApp.isLocked = true
      HitUtil.toaskShort(getString(R.string.notify_db_locked))
      // Cannot be used finishAfterTransition(), because binding invalid
      showQuickUnlockDialog()

      return false
    }
    return true
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    applyKpaTheme()
    enableEdgeToEdge()
    AutoSizeConfig.getInstance().screenHeight = ScreenUtils.getScreenHeight()
    AutoSizeConfig.getInstance().screenWidth = ScreenUtils.getScreenWidth()
    super.onCreate(savedInstanceState)

    // 进入系统多任务，界面变空白，设置无法截图
    if (!AppUtils.isAppDebug()) {
      window.setFlags(
        WindowManager.LayoutParams.FLAG_SECURE,
        WindowManager.LayoutParams.FLAG_SECURE
      )
    }

    handleStatusBar()
  }

  /**
   * 主题包（设置 → UI 设置 → 主题）。清单里的主题只负责首帧，这里在 super.onCreate 前换成
   * 当前主题的变体，布局里的 ?attr/kpa* 才解析得出来——换晚一步就没机会了，
   * AbsActivity 在 super.onCreate 里就已经 setContentView。
   */
  private fun applyKpaTheme() {
    setTheme(ThemeUtil.themeRes(this, themeVariant()))
  }

  /**
   * 清单里挂了专用窗口样式的页面要选对应变体（对话框式 / 无转场 / 启动页），
   * 否则换主题会把它们的窗口行为一起换掉。
   */
  open fun themeVariant(): ThemeUtil.Variant = ThemeUtil.Variant.BASE

  open fun handleStatusBar() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM){
      ImmersionBar.with(this)
        .statusBarColor(statusBarColor())
        .autoDarkModeEnable(true)
        .autoStatusBarDarkModeEnable(true, 0.2f) //自动状态栏字体变色，必须指定状态栏颜色才可以自动变色哦
        .flymeOSStatusBarFontColor(R.color.text_black_color)
        // .hideBar(BarHide.FLAG_HIDE_STATUS_BAR)
        .autoNavigationBarDarkModeEnable(true, 0.2f) // 自动导航栏图标变色，必须指定导航栏颜色才可以自动变色哦
        .navigationBarColor(R.color.background_color)
        .statusBarDarkFont(
          true, 0.2f
        )  //原理：如果当前设备支持状态栏字体变色，会设置状态栏字体为黑色，如果当前设备不支持状态栏字体变色，会使当前状态栏加上透明度，否则不执行透明度
        .init()
    }
    // 顶部避让全版本走同一条路（见 handleTopEdge）
    handleTopEdge()
  }

  /**
   * root 顶部 padding = 真实状态栏 inset，全版本一致。
   *
   * 低版本原来靠 ImmersionBar 的 fitsSystemWindows(true) 避让，它垫的是
   * `android.R.id.content`（root 的父节点），且高度取自己那套 BarConfig：
   * API 31 模拟器实测 content padding 152、root 落到 y=152，而 WindowInsets 给的
   * 真实 inset 是 145。内容整体在状态栏以下，玻璃层的负 margin 最多抵到 root 上沿，
   * 抬不进状态栏 → 那一条露成实色带。垫条去掉后由这里统一下推，root 又必须
   * clipToPadding=false，玻璃才能铺到 y=0。
   */
  private fun handleTopEdge(){
    binding?.root?.handleTopEdge { v, h ->
      v.updatePadding(top = h)
      if (glassThroughStatusBar()) onStatusBarInset(h)
    }
  }

  /**
   * 状态栏底色（ColorRes）。玻璃页覆写为透明，让铺到状态栏底下的玻璃透出来，
   * 免得在页面里再抄一份 ImmersionBar 配方。
   */
  open fun statusBarColor(): Int = R.color.background_color

  /**
   * 玻璃层要铺到状态栏底下的页面打开这个开关：基类在把状态栏 inset 加到 root padding 的
   * 同一处，把同一个值回调给 [onStatusBarInset]，页面只管抬自己的玻璃层。
   * 别在页面里各写一份 BarUtils.getStatusBarHeight() —— 那读的是框架旧 dimen
   * status_bar_height（24dp，API 31 模拟器实测 66px），刘海机上真实 inset 大得多
   * （同一台 145px，API 37 真机 51.8dp），按旧值抬玻璃层就抬不到位，
   * 状态栏那一条露裸底色。
   */
  open fun glassThroughStatusBar(): Boolean = false

  /**
   * 与 root top padding 同源的真实状态栏 inset（0 = 状态栏已隐藏），全版本由
   * [handleTopEdge] 的 insets 派发回调。
   */
  open fun onStatusBarInset(statusBarPx: Int) = Unit

  override fun attachBaseContext(newBase: Context?) {
    super.attachBaseContext(LanguageUtil.setLanguage(newBase!!, BaseApp.currentLang))
  }

  protected fun showQuickUnlockDialog() {
    KeepassAUtil.instance.lockDb(DbLockTrigger.MANUAL_LOCK)
  }

  override fun onRestart() {
    super.onRestart()
    Timber.d("onRestart")
    when (ForegroundReturnLockPlanner.plan(
      isHomeActivity = KpaUtil.isHomeActivity(this),
      hasOpenDb = !BaseApp.KDB.isNull(),
      isLocked = BaseApp.isLocked
    )) {
      ForegroundReturnLockAction.LOCK_ONLY -> {
        BaseApp.handler.postDelayed({
          KeepassAUtil.instance.lockDb(DbLockTrigger.FOREGROUND_RETURN)
        }, 150)
      }

      ForegroundReturnLockAction.NONE -> Unit
    }
  }

  var isStartOtherActivity = false
  override fun startActivity(
    intent: Intent?,
    options: Bundle?
  ) {
    super.startActivity(intent, options)
    isStartOtherActivity = true
  }

  /**
   * Android10 Activity的onStop方法可能会导致共享元素动画失效，通过反射注入恢复共享元素动画
   * @param activity
   */
  fun updateResume(activity: Activity) {
    if (!isStartOtherActivity) {
      return
    }
    Looper.myQueue()
      .addIdleHandler {
        try {
          Timber.d("updateResume")
          ActivityOptions.makeSceneTransitionAnimation(this)
          // ReflectionUtil.getField 是 Java 平台类型，新系统上字段可能不存在而返回 null，
          // 直接赋给非空类型会抛 "getField(...) must not be null"，xlog 里满屏误导性 NPE（issue #125）
          val stateField: Field = ReflectionUtil.getField(
            Activity::class.java,
            "mActivityTransitionState"
          ) ?: return@addIdleHandler false

          val stateObj = stateField.get(activity) ?: return@addIdleHandler false
          val activityTransitionStateClazz =
            classLoader.loadClass("android.app.ActivityTransitionState")

          val mPendingExitNamesField: Field = ReflectionUtil.getField(
            activityTransitionStateClazz,
            "mPendingExitNames"
          ) ?: return@addIdleHandler false
          val b = buildSharedElements()
          mPendingExitNamesField.set(stateObj, b)
        } catch (e: java.lang.Exception) {
          Timber.e(e)
        }
        return@addIdleHandler false
      }
  }

  /**
   * @param sharedElements 共享元素属性
   */
  open fun buildSharedElements(vararg sharedElements: Pair<View, String>): ArrayList<String> {
    val names = ArrayList<String>()
    for (i in sharedElements.indices) {
      val sharedElement: Pair<View, String> = sharedElements[i]
      val sharedElementName = sharedElement.second
        ?: throw IllegalArgumentException("Shared element name must not be null")
      names.add(sharedElementName)
    }
    return names
  }

  override fun onResume() {
    super.onResume()
    // 启动定时器
    KeepassAUtil.instance.startLockTimer(this)
  }

  override fun onUserInteraction() {
    super.onUserInteraction()
    if (KpaUtil.isHomeActivity(this) || BaseApp.KDB.isNull() || BaseApp.isLocked) {
      return
    }
    AutoLockDbUtil.get().onUserActivity()
  }
}
