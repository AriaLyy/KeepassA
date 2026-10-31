/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.launcher

import android.app.Activity
import android.app.PendingIntent
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.os.Bundle
import android.view.autofill.AutofillManager
import androidx.core.app.ActivityOptionsCompat
import androidx.core.splashscreen.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.alibaba.android.arouter.facade.annotation.Autowired
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.arialyy.frame.router.Routerfit
import com.gyf.immersionbar.ImmersionBar
import com.lyy.keepassa.R
import com.lyy.keepassa.R.layout
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.databinding.ActivityLauncherBinding
import com.lyy.keepassa.entity.AutoFillParam
import com.lyy.keepassa.entity.DbHistoryRecord
import com.lyy.keepassa.event.ChangeDbEvent
import com.lyy.keepassa.event.DbHistoryEvent
import com.lyy.keepassa.router.ActivityRouter
import com.lyy.keepassa.router.FragmentRouter
import com.lyy.keepassa.util.EventBusHelper
import com.lyy.keepassa.util.LauncherIconManager
import com.lyy.keepassa.util.ThemeUtil
import com.lyy.keepassa.util.handleTopEdge
import com.lyy.keepassa.util.loadImg
import com.lyy.keepassa.util.cloud.merge.pending.PendingMergeNotificationManager
import com.lyy.keepassa.util.cloud.merge.pending.PendingMergeResumeCoordinator
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode.MAIN
import timber.log.Timber
import androidx.core.content.ContextCompat

@Route(path = "/launcher/activity")
// open：主题专属桌面入口（LauncherAliasSea/Fox）继承它，让系统闪屏读到各入口自己的主题
open class LauncherActivity : BaseActivity<ActivityLauncherBinding>() {

  private lateinit var module: LauncherModule
  private var changeDbFragment: ChangeDbFragment? = null
  private var openDbFragment: OpenDbFragment? = null
  private var isChangeDb = false
  private var isReady = true
  private var splash: SplashScreen? = null

  /**
   * 启动类型，只有含有历史打开记录时，该记录才有效
   */
  @Autowired(name = KEY_OPEN_TYPE)
  @JvmField
  var type = OPEN_TYPE_OPEN_DB

  private val saveEntityDelegate = SaveEntityDelegate(this)
  private val searchEntityDelegate = SearchEntityDelegate(this)

  override fun themeVariant(): ThemeUtil.Variant = ThemeUtil.Variant.SPLASH

  override fun setLayoutId(): Int {
    return layout.activity_launcher
  }

  override fun initData(savedInstanceState: Bundle?) {
    splash = installSplashScreen()
    super.initData(savedInstanceState)
    ARouter.getInstance().inject(this)
    EventBusHelper.reg(this)
    module = ViewModelProvider(this)[LauncherModule::class.java]
    handlePendingMergeNotificationIntent(intent)
    getAutoFillParam()

    module.showPrivacyAgreement(this)

    initUI()
    module.securityCheck(this)
    splash?.setKeepOnScreenCondition {
      isReady
    }
  }


  override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    setIntent(intent)
    handlePendingMergeNotificationIntent(intent)
    getAutoFillParam()
  }

  private fun handlePendingMergeNotificationIntent(intent: Intent?) {
    if (intent?.action != PendingMergeNotificationManager.ACTION_RESOLVE_PENDING_MERGE) return
    intent.getStringExtra(PendingMergeNotificationManager.EXTRA_PENDING_MERGE_TASK_ID)
      ?.let(PendingMergeResumeCoordinator::onNotificationClicked)
  }

  private fun getAutoFillParam() {
    module.autoFillParam = intent.getParcelableExtra(KEY_AUTO_FILL_PARAM)
    module.autoFillParam?.let {
      module.autoFillDelegate = if (it.isSave) {
        saveEntityDelegate
      } else {
        searchEntityDelegate
      }
    }
  }

  override fun finish() {
    super.finish()
  }

  override fun finishAffinity() {
    super.finishAffinity()
  }

  override fun handleStatusBar() {
    // super.handleStatusBar()
    ImmersionBar.with(this)
      .transparentStatusBar()
      .transparentNavigationBar()
      .autoDarkModeEnable(true)
      .autoStatusBarDarkModeEnable(true, 0.2f) //自动状态栏字体变色，必须指定状态栏颜色才可以自动变色哦
      .flymeOSStatusBarFontColor(R.color.text_black_color)
      .autoNavigationBarDarkModeEnable(true, 0.2f) // 自动导航栏图标变色，必须指定导航栏颜色才可以自动变色哦
      .statusBarDarkFont(
        true, 0.2f
      )  //原理：如果当前设备支持状态栏字体变色，会设置状态栏字体为黑色，如果当前设备不支持状态栏字体变色，会使当前状态栏加上透明度，否则不执行透明度
      .init()
  }

  /**
   * 初始化界面
   */
  private fun initUI() {
    // https://www.vecteezy.com/vector-art/3452115-wildlife-elk-in-forest-nature-landscape-vector-illustration
    binding.ivBg.loadImg(ContextCompat.getDrawable(this, ThemeUtil.getThemeLauncherBg(this)))
    module.getLastOpenDbHistory(this)
      .observe(this, Observer { t ->
        val fragment: Fragment
        val tag: String
        if (t == null) {
          val p = buildChangDbFragment()
          tag = p.first
          changeDbFragment = p.second
          fragment = changeDbFragment!!
        } else {
          if (type == OPEN_TYPE_CHANGE_DB) {
            val p = buildChangDbFragment()
            tag = p.first
            changeDbFragment = p.second
            fragment = changeDbFragment!!
          } else {
            val p = buildOpenDbFragment(record = t)
            tag = p.first
            openDbFragment = p.second
            fragment = openDbFragment!!
          }
        }

        supportFragmentManager.beginTransaction()
          .replace(R.id.content, fragment, tag)
          .commitNow()
        isReady = false
      })
  }

  override fun onStart() {
    super.onStart()

    // 如果数据库已经打开，直接启用到主页，用于快捷方式添加数据后返回的情况
    if (BaseApp.KDB != null && !BaseApp.isLocked && !module.isFormAutoFill()) {
      Timber.d("数据库已经打开，进入主页")
      Routerfit.create(ActivityRouter::class.java, this).toMainActivity(
        opt = ActivityOptionsCompat.makeSceneTransitionAnimation(this)
      )
      // superFinish()
    }
  }

  fun superFinish() {
    super.finish()
  }

  internal fun shouldReturnUnlockResult(): Boolean {
    return intent.getBooleanExtra(EXTRA_RETURN_UNLOCK_RESULT, false)
  }

  internal fun finishUnlockResult(success: Boolean) {
    setResult(if (success) Activity.RESULT_OK else Activity.RESULT_CANCELED)
    superFinish()
  }

  /**
   * 切换数据库
   */
  fun changeDb() {
    if (changeDbFragment == null) {
      changeDbFragment = ChangeDbFragment()
    }
    supportFragmentManager.beginTransaction()
      .replace(R.id.content, changeDbFragment!!)
      .commitNow()
    isChangeDb = true
  }

  override fun onBackPressed() {
//    super.onBackPressed()
    if (isChangeDb) {
      supportFragmentManager.beginTransaction()
        .replace(R.id.content, openDbFragment!!)
        .commitNow()
      isChangeDb = false
      return
    }
    super.onBackPressed()
  }

  /**
   * da history is empty
   */
  @Subscribe(threadMode = MAIN)
  fun onHistoryEmpty(event: DbHistoryEvent) {
    if (event.isEmpty) {
      isChangeDb = false
    }
  }

  /**
   * 接收切换数据库的回调
   */
  @Subscribe(threadMode = MAIN)
  fun onDbChange(event: ChangeDbEvent) {
    val record = DbHistoryRecord(
      time = System.currentTimeMillis(),
      type = event.uriType.name,
      localDbUri = event.localFileUri.toString(),
      cloudDiskPath = event.cloudPath,
      keyUri = event.keyUri.toString(),
      dbName = event.dbName
    )
    var tag: String = OpenDbFragment.FM_TAG
    if (openDbFragment == null) {
      val p = buildOpenDbFragment(record)
      tag = p.first
      openDbFragment = p.second
    }
    supportFragmentManager.beginTransaction()
      .replace(R.id.content, openDbFragment!!, tag)
      .commitNowAllowingStateLoss()
    openDbFragment!!.updateData(dbRecord = record)
  }

  private fun buildChangDbFragment(): Pair<String, ChangeDbFragment> {
    var fragment = supportFragmentManager.findFragmentByTag(ChangeDbFragment.FM_TAG)
    if (fragment == null || fragment !is ChangeDbFragment) {
      fragment = Routerfit.create(FragmentRouter::class.java).getChangeDbFragment()
    }
    return Pair(ChangeDbFragment.FM_TAG, fragment)
  }

  private fun buildOpenDbFragment(record: DbHistoryRecord): Pair<String, OpenDbFragment> {
    var fragment = supportFragmentManager.findFragmentByTag(OpenDbFragment.FM_TAG)
    if (fragment == null || fragment !is OpenDbFragment) {
      fragment = Routerfit.create(FragmentRouter::class.java).getOpenDbFragment(record)
    }
    return Pair(OpenDbFragment.FM_TAG, fragment)
  }

  override fun onDestroy() {
    super.onDestroy()
    EventBusHelper.unReg(this)
  }

  companion object {

    // Unique autofillId for dataset intents.
    const val KEY_AUTO_FILL_PARAM = "KEY_AUTO_FILL_PARAM"
    const val KEY_OPEN_TYPE = "KEY_OPEN_TYPE"
    const val KEY_PKG_NAME = "DATA_PKG_NAME"
    const val OPEN_TYPE_CHANGE_DB = 1
    const val OPEN_TYPE_OPEN_DB = 2
    const val EXTRA_ENTRY_ID = "EXTRA_ENTRY_ID"
    const val EXTRA_RETURN_UNLOCK_RESULT = "EXTRA_RETURN_UNLOCK_RESULT"

    // PendingIntent request codes,区分不同用途,避免 FLAG_CANCEL_CURRENT 互相取消
    const val REQ_CODE_NOTIFICATION = 0
    const val REQ_CODE_AUTOFILL_QUERY = 1
    const val REQ_CODE_AUTOFILL_SAVE = 2
    const val REQ_CODE_CREDENTIAL_UNLOCK = 3

    /**
     * 应用内一切显式打开启动页的 Intent 一律走这里。
     * 主题专属桌面图标生效期间，真实 LauncherActivity 组件处于禁用态，
     * 显式 Intent 打它会直接 ActivityNotFoundException，要打当前启用的入口（alias 或本体）。
     */
    private fun launcherEntryIntent(context: Context): Intent =
      Intent().setComponent(LauncherIconManager.launcherComponent(context))

    internal fun startLauncherActivity(
      context: Context,
      flags: Int = -1
    ) {
      context.startActivity(launcherEntryIntent(context).apply {
        if (flags != -1) {
          this.flags = flags
        }
      })
    }

    internal fun createUnlockResultIntent(context: Context): Intent {
      return launcherEntryIntent(context).apply {
        putExtra(EXTRA_RETURN_UNLOCK_RESULT, true)
      }
    }

    /**
     * 从通知进入登录页
     */
    internal fun createLauncherPending(context: Context): PendingIntent {
      return PendingIntent.getActivity(
        context,
        REQ_CODE_NOTIFICATION,
        launcherEntryIntent(context),
        PendingIntent.FLAG_IMMUTABLE
      )
    }

    /**
     * 数据库未解锁
     * @param apkPackageName 第三方apk包名
     */
    internal fun getAuthDbIntentSender(
      context: Context,
      apkPackageName: String,
      structure: AssistStructure? = null,
      domain: String? = null
    ): IntentSender {
      val intent = launcherEntryIntent(context).also {
        it.putExtra(KEY_AUTO_FILL_PARAM, AutoFillParam(apkPkgName = apkPackageName, domain = domain))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          structure?.let { stru ->
            it.putExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE, stru)
          }
        }

      }
      return PendingIntent.getActivity(
        context,
        REQ_CODE_AUTOFILL_QUERY,
        intent,
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
        .intentSender
    }

    /**
     * 数据库未解锁，保存数据时打开数据库，并保存
     *
     * requestCode 与 [getAuthDbIntentSender] 区分,避免 FLAG_CANCEL_CURRENT
     * 互相取消导致 IntentSender 失效。
     */
    internal fun authAndSaveDb(
      context: Context,
      apkPackageName: String,
      domain: String? = null,
      userName: String,
      pass: String,
      clazz: Class<out Activity>
    ): IntentSender {
      // 调用方传 QuickUnlockActivity 时直打；传启动页时走当前启用入口（见 launcherEntryIntent）
      val intent = (
          if (clazz == LauncherActivity::class.java) launcherEntryIntent(context)
          else Intent(context, clazz)
          ).also {
        it.putExtra(
          KEY_AUTO_FILL_PARAM, AutoFillParam(
            apkPkgName = apkPackageName,
            domain = domain,
            isSave = true,
            saveUserName = userName,
            savePass = pass
          )
        )
        it.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
      }
      return PendingIntent.getActivity(
        context,
        REQ_CODE_AUTOFILL_SAVE,
        intent,
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
        .intentSender
    }
  }
}
