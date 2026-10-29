/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.create

import android.graphics.Color
import android.os.Bundle
import android.text.TextUtils
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.ContextCompat
import androidx.core.view.updateLayoutParams
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.transition.Transition
import androidx.transition.TransitionInflater
import com.alibaba.android.arouter.facade.annotation.Route
import com.arialyy.frame.router.Routerfit
import com.blankj.utilcode.util.ToastUtils
import com.gyf.immersionbar.ImmersionBar
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.databinding.ActivityCreateDbBinding
import com.lyy.keepassa.router.ActivityRouter
import com.lyy.keepassa.util.CreateDbStepPolicy
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.handleBottomEdge
import com.lyy.keepassa.widget.toPx
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import com.lyy.keepassa.util.ThemeUtil

/**
 * 创建见数据库页面
 */
@Route(path = "/launcher/createDb")
class CreateDbActivity : BaseActivity<ActivityCreateDbBinding>(), View.OnClickListener {
  private var curSetup = 1
  private lateinit var firstFragment: CreateDbFirstFragment
  private var secondFragment: CreateDbSecondFragment? = null
  private lateinit var module: CreateDbModule

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    module = ViewModelProvider(this).get(CreateDbModule::class.java)
    toolbar.setTitle(R.string.create_db)
    transparentToolbar()
    binding.next.setOnClickListener(this)
    binding.up.setOnClickListener(this)
    firstFragment = CreateDbFirstFragment()
    val transaction = supportFragmentManager.beginTransaction()
    transaction.replace(R.id.content, firstFragment)
    transaction.commitNow()
    listenerOpenDb()
    handleEdge2Edge()
  }

  override fun handleStatusBar() {
    // 插画贯通到顶：状态栏透明，与 LauncherActivity 同配方
    ImmersionBar.with(this)
      .transparentStatusBar()
      .transparentNavigationBar()
      .autoDarkModeEnable(true)
      .autoStatusBarDarkModeEnable(true, 0.2f)
      .flymeOSStatusBarFontColor(R.color.text_black_color)
      .autoNavigationBarDarkModeEnable(true, 0.2f)
      .statusBarDarkFont(true, 0.2f)
      .init()
  }

  /**
   * layout_action_bar 原样 include，仅运行时把底色/阴影去掉、文字图标反白，
   * 适配插画贯通的透明标题栏
   */
  private fun transparentToolbar() {
    toolbar.elevation = 0f
    toolbar.setBackgroundColor(Color.TRANSPARENT)
    val onBg = ThemeUtil.color(this, R.attr.kpaOnLauncherBg, R.color.theme_elk_on_launcher_bg)
    toolbar.setTitleTextColor(onBg)
    toolbar.navigationIcon?.mutate()?.setTint(onBg)
  }

  private fun handleEdge2Edge() {
    binding.flowBottom.handleBottomEdge { view, i ->
      view.updateLayoutParams<ConstraintLayout.LayoutParams> {
        bottomMargin = i
      }
    }
  }

  private fun listenerOpenDb() {
    lifecycleScope.launch {
      KpaUtil.kdbOpenService.openDbFlow.collectLatest {
        if (it == null) {
          ToastUtils.showShort("${getString(R.string.open_db)}${getString(R.string.fail)}")
          return@collectLatest
        }
        Timber.d("创建数据库成功")
        HitUtil.toaskShort(getString(R.string.hint_db_create_success, module.dbName))
        Routerfit.create(ActivityRouter::class.java, this@CreateDbActivity).toMainActivity(
          opt = ActivityOptionsCompat.makeSceneTransitionAnimation(this@CreateDbActivity)
        )
        KeepassAUtil.instance.saveLastOpenDbHistory(BaseApp.dbRecord)
        finishAfterTransition()
      }
    }
  }

  /**
   * 右 -> 左
   */
  private fun getRlAnim(): Transition? {
    return TransitionInflater.from(this)
      .inflateTransition(R.transition.slide_enter)
  }

  /**
   * 左 -> 右
   */
  private fun getLrAnim(): Transition? {
    return TransitionInflater.from(this)
      .inflateTransition(R.transition.slide_exit)
  }

  override fun setLayoutId(): Int {
    return R.layout.activity_create_db
  }

  override fun onBackPressed() {
    if (curSetup == 2) {
      upFragment()
    } else {
      finishAfterTransition()
    }
  }

  override fun onClick(v: View?) {
    if (KeepassAUtil.instance.isFastClick()) {
      return
    }
    when (v!!.id) {
      R.id.next -> {
        if (curSetup == 1) {
//          startNextFragment()
          firstFragment.startNext()
        } else { // 完成
          done()
        }
      }

      R.id.up -> upFragment()
    }
  }

  /**
   * 完成信息输入，并创建数据库
   */
  private fun done() {
    // 密码需要重新获取，将密码设置到module中；校验失败（空/两次不一致）时 getPass 已提示，不再继续创建
    if (secondFragment?.getPass() == null) {
      return
    }
    module.createAndOpenDb()
  }

  /**
   * 开始设置密码
   */
  fun startNextFragment() {
    if (TextUtils.isEmpty(firstFragment.getDbName())) {
      firstFragment.handleDbNameNull()
      return
    } else if (module.localDbUri == null) {
      firstFragment.showSaveTypeDialog()
      return
    }
    curSetup = 2
    binding.next.setText(R.string.done)
    binding.up.visibility = View.VISIBLE

    if (secondFragment == null) {
      secondFragment = CreateDbSecondFragment()
    }
    /*
     * 重新设置动画：
     * fragment1 （进入）左 -> 右；（退出）左 -> 右
     * fragment2 （进入）右 -> 左；（退出）左 -> 右
     */
    firstFragment.exitTransition = getLrAnim()
    secondFragment!!.enterTransition = getRlAnim()

    val changeBoundsTransition = TransitionInflater.from(this)
//        .inflateTransition(R.transition.changebounds_with_arcmotion)
      .inflateTransition(android.R.transition.move)
    secondFragment!!.sharedElementEnterTransition = changeBoundsTransition

    supportFragmentManager.beginTransaction()
      .replace(R.id.content, secondFragment!!)
      .addSharedElement(firstFragment.getShareElement(), getString(R.string.transition_db_name))
      .commit()
//    changeBg(true)
  }

  /**
   * 返回设置数据库路径
   */
  private fun upFragment() {
    curSetup = 1
    binding.next.setText(R.string.next)
    binding.up.visibility = View.INVISIBLE

    // 进程回收重建等场景下，上一步按钮可见而 secondFragment 引用已丢
    // （Crashlytics 088680ab），决策收在 CreateDbStepPolicy
    when (CreateDbStepPolicy.resolveUp(hasSecondFragment = secondFragment != null)) {
      CreateDbStepPolicy.UpAction.RESET_TO_FIRST -> return
      CreateDbStepPolicy.UpAction.ANIMATE_BACK -> animateBackToFirst()
    }
  }

  private fun animateBackToFirst() {
    val second = secondFragment ?: return

    /*
     * 重新设置动画：
     * fragment1 （进入）左 -> 右；（退出）右 -> 左
     * fragment2 （进入）右 -> 左；（退出）右 -> 左
     */
    firstFragment.enterTransition = getLrAnim()
    firstFragment.exitTransition = getRlAnim()
    second.exitTransition = getRlAnim()

    val changeBoundsTransition = TransitionInflater.from(this)
//        .inflateTransition(R.transition.changebounds_with_arcmotion)
      .inflateTransition(android.R.transition.move)
    firstFragment.sharedElementEnterTransition = changeBoundsTransition
    supportFragmentManager.beginTransaction()
      .replace(R.id.content, firstFragment)
      .addSharedElement(second.getShareElement(), getString(R.string.transition_db_name))
      .commitNow()
//    changeBg(false)
  }
}