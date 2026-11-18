/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.main

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.app.ActivityOptions
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Pair
import android.view.View
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModelProvider
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.AndroidUtils
import com.arialyy.frame.util.ResUtil
import com.lyy.keepassa.R
import com.lyy.keepassa.R.string
import com.lyy.keepassa.base.AnimState
import com.lyy.keepassa.base.AnimState.NOT_ANIM
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.databinding.ActivityChangeDbBinding
import com.lyy.keepassa.event.CheckEnvEvent
import com.lyy.keepassa.event.LauncherIconEvent
import com.lyy.keepassa.event.ModifyDbNameEvent
import com.lyy.keepassa.router.ActivityRouter
import com.lyy.keepassa.router.ServiceRouter
import com.lyy.keepassa.service.feat.XLogFeature
import com.lyy.keepassa.util.DbLockTrigger
import com.lyy.keepassa.util.EventBusHelper
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.LauncherIconManager
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.LanguageUtil
import com.lyy.keepassa.util.hasGms
import com.lyy.keepassa.view.dialog.DonateDialog
import org.greenrobot.eventbus.Subscribe
import org.greenrobot.eventbus.ThreadMode.MAIN
import java.io.File
import java.util.Locale

/**
 * 主页下拉设置
 */
class MainSettingActivity : BaseActivity<ActivityChangeDbBinding>(), View.OnClickListener {

  private lateinit var module: MainModule

  companion object {
    const val arrowAnimDuration = 100L
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.enterTransition.excludeTarget(android.R.id.statusBarBackground, true)
    window.enterTransition.excludeTarget(android.R.id.navigationBarBackground, true)
  }

  override fun setLayoutId(): Int {
    return R.layout.activity_change_db
  }

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    module = ViewModelProvider(this).get(MainModule::class.java)
    EventBusHelper.reg(this)
    // 左上角应用图标跟主题走（桌面图标是 alias 切的，应用内要用资源映射）
    binding.appIcon.setImageResource(LauncherIconManager.iconRes(this))
    binding.kpaToolbar.setOnClickListener(this)
    binding.close.setOnClickListener(this)
    binding.arrow.rotation = 180f
    binding.dbName.text = BaseApp.dbFileName
    binding.dbVersion.text = BaseApp.dbName
    binding.changeSetting.setOnClickListener(this)
    binding.appSetting.setOnClickListener(this)
    binding.changeDb.setOnClickListener(this)
    binding.appFeedback.setOnClickListener(this)
    binding.appFavorite.setOnClickListener(this)
    binding.tvDonate.setOnClickListener(this)
    binding.debug.setOnClickListener(this)
    module.setEcoIcon(this, binding.dbName)
    if (LanguageUtil.getSysCurrentLan() != Locale.CHINA) {
      binding.tvTranslate.visibility = View.VISIBLE
      binding.tvTranslate.setOnClickListener(this)
    }
  }

  private fun startArrowAnim() {
    val anim = ObjectAnimator.ofFloat(binding.arrow, "rotation", 180f, 360f)
    anim.duration = arrowAnimDuration
    anim.addListener(object : AnimatorListenerAdapter() {
      override fun onAnimationEnd(animation: Animator) {
        super.onAnimationEnd(animation)
        binding.kpaToolbar.setBackgroundColor(ResUtil.getColor(R.color.background_color))
        finishAfterTransition()
        binding.arrow.visibility = View.GONE
      }
    })
    anim.start()
  }

  override fun onBackPressed() {
//    super.onBackPressed()
    startArrowAnim()
  }

  override fun onResume() {
    super.onResume()
    updateResume(this)
  }

  override fun buildSharedElements(vararg sharedElements: Pair<View, String>): ArrayList<String> {
    val appIcon =
      Pair<View, String>(binding.appIcon, getString(string.transition_app_icon))
    val dbName =
      Pair<View, String>(binding.dbName, getString(string.transition_db_name))
    val dbVersion =
      Pair<View, String>(binding.dbVersion, getString(string.transition_db_version))
    val dbLittle =
      Pair<View, String>(binding.arrow, getString(string.transition_db_little))
    return super.buildSharedElements(appIcon, dbName, dbVersion, dbLittle)
  }

  @Subscribe(threadMode = MAIN)
  fun onCheckEnv(event: CheckEnvEvent) {
    module.setEcoIcon(this, binding.dbName)
  }

  @Subscribe(threadMode = MAIN)
  fun onDnNameModify(event: ModifyDbNameEvent) {
    binding.dbVersion.text = BaseApp.dbName
  }

  @Subscribe(threadMode = MAIN)
  fun onLauncherIcon(event: LauncherIconEvent) {
    binding.appIcon.setImageResource(LauncherIconManager.iconRes(this))
  }

  override fun onClick(v: View?) {
    if (KeepassAUtil.instance.isFastClick()) {
      return
    }
    when (v!!.id) {
      R.id.kpa_toolbar, R.id.close -> {
        startArrowAnim()
//        finishAfterTransition()
      }

      R.id.change_setting -> {
        Routerfit.create(ActivityRouter::class.java, this).toDbSetting(
          opt = ActivityOptionsCompat.makeSceneTransitionAnimation(this)
        )
      }

      R.id.app_setting -> {
        Routerfit.create(ActivityRouter::class.java, this).toAppSetting(
          opt = ActivityOptionsCompat.makeSceneTransitionAnimation(this)
        )
      }

      R.id.change_db -> {
        KeepassAUtil.instance.lockDb(DbLockTrigger.MANUAL_LOCK)
      }

      R.id.app_feedback -> {
//        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
//          data = Uri.parse("mailto:") // 确保只有邮件应用能接收
//          putExtra(Intent.EXTRA_EMAIL, arrayOf("dornkpa@gmail.com"))
//          putExtra(Intent.EXTRA_SUBJECT, "Hello, KeepassA")
//          putExtra(
//              Intent.EXTRA_TEXT,
//              getString(
//                  R.string.feedback_email_msg, AndroidUtils.getDeviceBrand(),
//                  AndroidUtils.getDeviceModel(), AndroidUtils.getSystemVersion(),
//                  AndroidUtils.getMetrics(this@MainSettingActivity),
//                  AndroidUtils.getVersionName(this@MainSettingActivity)
//              )
//          )
//          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
//        }
//        if (emailIntent.resolveActivity(packageManager) != null) {
//          startActivity(emailIntent)
//        } else {
//          HitUtil.toaskShort(getString(R.string.send_email_fail))
//        }
        startActivity(Intent(Intent.ACTION_VIEW).apply {
          data = Uri.parse("https://github.com/AriaLyy/KeepassA/issues")
        })
      }

      R.id.app_favorite -> {
        if (AndroidUtils.hasAnyMarket(this)) {
          val markIntent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse("market://details?id=com.lyy.keepassa")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
          startActivity(markIntent)
          return
        }
        HitUtil.toaskShort(getString(R.string.mark_not_exit))
      }

      R.id.tvDonate -> {
        val donateDialog = DonateDialog()
        donateDialog.show()
      }

      R.id.tvTranslate -> {
        KpaUtil.openUrlWithBrowser("https://hosted.weblate.org/projects/keepassa/string/")
      }

      R.id.debug -> {
        val sendIntent = Intent().apply {
          action = Intent.ACTION_SEND
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
          addCategory("android.intent.category.DEFAULT")
          val uri = FileProvider.getUriForFile(
            this@MainSettingActivity,
            "${packageName}.provider",
            File(XLogFeature.getLogPath())
          )
          putExtra(Intent.EXTRA_STREAM, uri)
          type = "*/*"
        }
        startActivity(Intent.createChooser(sendIntent, XLogFeature.getLogName()))
      }
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    EventBusHelper.unReg(this)
  }
}
