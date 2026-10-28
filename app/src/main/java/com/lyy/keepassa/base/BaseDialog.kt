/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.base

import android.content.Context
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.databinding.ViewDataBinding
import androidx.fragment.app.FragmentManager
import com.arialyy.frame.base.FrameDialog
import com.lyy.keepassa.util.LanguageUtil
import timber.log.Timber

/**
 * @Author laoyuyu
 * @Description
 * @Date 2021/1/13
 **/
abstract class BaseDialog<VB : ViewDataBinding> : FrameDialog<VB>() {

  private var onDismissListener: OnDialogDismissListener? = null

  fun setOnDismissListener(dismissListener: OnDialogDismissListener) {
    this.onDismissListener = dismissListener
  }

  override fun initData() {
    super.initData()
    dialog?.window?.decorView?.setOnSystemUiVisibilityChangeListener { _ ->
      val uiOptions = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or  //布局位于状态栏下方
        View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
      dialog?.window?.decorView?.systemUiVisibility = uiOptions
    }
  }

  override fun onAttach(context: Context) {
    super.onAttach(LanguageUtil.setLanguage(context, BaseApp.currentLang))
  }

  fun show(manager: FragmentManager) {
    show(manager, this::class.java.simpleName)
  }

  override fun show(manager: FragmentManager, tag: String?) {
    if (manager.isStateSaved) {
      Timber.d("ac 已经保存状态了，不再启动对话框")
      return
    }
    if (isAdded) {
      Timber.d("fragment 已经被add")
      return
    }
    var realTag = tag
    val occupant = if (tag == null) null else manager.findFragmentByTag(tag)
    if (occupant != null && occupant !== this) {
      if (!allowConcurrentInstances) {
        Timber.d("tag %s 已被其它实例占用，忽略本次 show", tag)
        return
      }
      // tag 默认是类名，同类不同实例会撞车：隐私协议弹窗和 root 警告同为 MsgDialog，后一个原本会被
      // 上面的判断静默吞掉。允许共存时改用实例唯一 tag。
      realTag = "$tag#${System.identityHashCode(this)}"
    }
    try {
      //在每个add事务前增加一个remove事务，防止连续的add，需要使用的commit 而非其他方法
      manager.beginTransaction().remove(this).commit()
      super.show(manager, realTag)
    } catch (e: Exception) {
      //同一实例使用不同的tag会异常,这里捕获一下
      Timber.e(e)
    }
  }

  /**
   * 同一个类的不同实例是否允许同时存在。默认 false：沿用按类名去重的老行为
   * （LoadingDialog 由两个服务各持一个实例，放开会出现两层遮罩叠加、关一层还剩一层）。
   * 内容各不相同、需要先后并存的对话框（如 MsgDialog）自己覆盖成 true。
   */
  protected open val allowConcurrentInstances: Boolean get() = false

  override fun dismiss() {
    if (!isVisible) {
      Timber.d("fragment 还没被加载")
      return
    }
    if (childFragmentManager.isStateSaved) {
      Timber.d("状态已经保存，不再dismiss")
      return
    }
    onDismissListener?.onDismiss()
    super.dismiss()
  }

  override fun onDestroy() {
    super.onDestroy()
    onDismissListener = null
  }
}