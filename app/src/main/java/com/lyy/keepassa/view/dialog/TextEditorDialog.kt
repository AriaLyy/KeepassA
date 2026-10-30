/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.dialog

import android.view.View
import androidx.appcompat.widget.PopupMenu
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import com.alibaba.android.arouter.facade.annotation.Autowired
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.ToastUtils
import com.keepassdroid.database.PwDatabaseV4
import com.keepassdroid.database.PwEntryV4
import com.keepassdroid.database.security.ProtectedBinary
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseDialog
import com.lyy.keepassa.databinding.DialogTextEditorBinding
import com.lyy.keepassa.entity.CommonState.MODIFY
import com.lyy.keepassa.event.AttrFileEvent
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.util.CharsetDetector
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.cloud.DbSynUtil
import com.lyy.keepassa.view.create.entry.CreateEntryModule
import kotlinx.coroutines.launch
import timber.log.Timber
import java.nio.charset.StandardCharsets
import java.util.UUID

/**
 * 附件文本查看/编辑弹窗
 *
 * - 查看模式：只读展示，可选择字符编码重新解码
 * - 编辑模式：编辑内容后按当前编码写回附件
 * - uid 为空时（条目创建/编辑页），修改只写入 CreateEntryModule.fileCacheMap 缓存，
 *   由条目保存流程统一落库；uid 非空时（条目详情页）直接更新条目并保存数据库
 */
@Route(path = "/dialog/textEditor")
class TextEditorDialog : BaseDialog<DialogTextEditorBinding>() {

  @Autowired(name = "fileName")
  lateinit var fileName: String

  @Autowired(name = "file")
  lateinit var file: ProtectedBinary

  @Autowired(name = "uid")
  @JvmField
  var uid: UUID? = null

  /**
   * 原始字节（BOM 已剥离），编码切换时从它重新解码
   */
  private var fileBytes: ByteArray = ByteArray(0)
  private var hadUtf8Bom = false

  /**
   * 当前字符编码，供 dataBinding 展示
   */
  var charsetName: String = StandardCharsets.UTF_8.name()
  private var decodedText: String = ""
  private var editMode = false

  init {
    setStyle(DialogFragment.STYLE_NORMAL, R.style.FullScreenDialog)
  }

  override fun setLayoutId(): Int {
    return R.layout.dialog_text_editor
  }

  override fun initData() {
    super.initData()
    ARouter.getInstance().inject(this)
    binding.dialog = this
    // 键盘弹出时压缩窗口，避免保存/取消按钮被输入法盖住
    dialog?.window?.setSoftInputMode(
        android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
    )

    val raw = try {
      file.data.readBytes()
    } catch (e: Exception) {
      Timber.e(e, "读取附件失败: %s", fileName)
      ByteArray(0)
    }
    hadUtf8Bom = CharsetDetector.hasUtf8Bom(raw)
    fileBytes = CharsetDetector.stripBom(raw)
    charsetName = CharsetDetector.detect(raw)
    decodeAndShow()
  }

  private fun decodeAndShow() {
    decodedText = decode(fileBytes, charsetName)
    // dataBinding 只在绑定期求值一次，编码变化后手动刷新编码标签
    binding.tvCharset.text = charsetName
    if (editMode) {
      binding.etContent.setText(decodedText)
      binding.etContent.setSelection(decodedText.length)
    } else {
      binding.tvContent.text = decodedText
    }
  }

  private fun decode(bytes: ByteArray, charsetName: String): String {
    // 手动选择编码时用 REPLACE 展示，乱码符提示编码不匹配，而不是直接报错
    return String(bytes, java.nio.charset.Charset.forName(charsetName))
  }

  private fun isContentDirty(): Boolean {
    return editMode && binding.etContent.text?.toString() != decodedText
  }

  fun onBackClick(v: View) {
    if (!editMode) {
      dismiss()
      return
    }
    if (isContentDirty()) {
      confirmDiscard()
      return
    }
    exitEditMode()
    decodeAndShow()
  }

  /**
   * 切换到编辑模式
   */
  fun onEditClick(v: View) {
    editMode = true
    binding.etContent.setText(decodedText)
    binding.etContent.setSelection(decodedText.length)
    binding.msgScroll.isVisible = false
    binding.etContent.isVisible = true
    binding.btnBar.isVisible = true
    binding.ivEdit.isVisible = false
    // 编辑中禁用系统返回直接关闭，统一走 取消/保存 退出，避免误触丢内容
    isCancelable = false
    binding.etContent.requestFocus()
  }

  private fun exitEditMode() {
    editMode = false
    isCancelable = true
    binding.etContent.isVisible = false
    binding.btnBar.isVisible = false
    binding.msgScroll.isVisible = true
    binding.ivEdit.isVisible = true
  }

  fun onCancelClick(v: View) {
    if (isContentDirty()) {
      confirmDiscard()
      return
    }
    exitEditMode()
    decodeAndShow()
  }

  private fun confirmDiscard() {
    Routerfit.create(DialogRouter::class.java).showMsgDialog(
        msgTitle = ResUtil.getString(R.string.text_editor_discard_tip),
        msgContent = ResUtil.getString(R.string.text_editor_discard_content),
        cancelText = ResUtil.getString(R.string.cancel),
        enterText = ResUtil.getString(R.string.text_editor_discard_enter),
        btnClickListener = object : OnMsgBtClickListener {
          override fun onEnter(v: android.widget.Button) {
            exitEditMode()
            decodeAndShow()
          }
        }
    )
  }

  /**
   * 字符编码选择
   */
  fun onCharsetClick(v: View) {
    val popup = PopupMenu(requireContext(), v)
    val supported = CharsetDetector.CHARSET_CANDIDATES.filter {
      java.nio.charset.Charset.isSupported(it)
    }
    supported.forEachIndexed { index, name ->
      popup.menu.add(0, index, index, name)
    }
    popup.menu.setGroupCheckable(0, true, true)
    supported.indexOf(charsetName).takeIf { it >= 0 }?.let { index ->
      popup.menu.findItem(index)?.isChecked = true
    }
    popup.setOnMenuItemClickListener { item ->
      val target = supported[item.itemId]
      if (target != charsetName) {
        switchCharset(target)
      }
      true
    }
    popup.show()
  }

  private fun switchCharset(target: String) {
    if (isContentDirty()) {
      Routerfit.create(DialogRouter::class.java).showMsgDialog(
          msgTitle = ResUtil.getString(R.string.text_editor_switch_charset_tip),
          msgContent = ResUtil.getString(R.string.text_editor_switch_charset_content),
          cancelText = ResUtil.getString(R.string.cancel),
          enterText = ResUtil.getString(R.string.enter),
          btnClickListener = object : OnMsgBtClickListener {
            override fun onEnter(v: android.widget.Button) {
              charsetName = target
              decodeAndShow()
            }
          }
      )
      return
    }
    charsetName = target
    decodeAndShow()
  }

  /**
   * 保存修改
   */
  fun onSaveClick(v: View) {
    val text = binding.etContent.text?.toString() ?: return
    val bytes = CharsetDetector.encode(text, charsetName, hadUtf8Bom)
    val pm = BaseApp.KDB.pm

    val entry = uid?.let { pm.entries[it] as? PwEntryV4 }
    if (uid != null && entry == null) {
      ToastUtils.showLong(ResUtil.getString(R.string.entry_not_found))
      return
    }

    val newBinary = ProtectedBinary(file.isProtected, bytes)
    // 新二进制先入池，保存时按引用去重写入
    (pm as? PwDatabaseV4)?.binPool?.poolAdd(newBinary)

    if (entry != null) {
      // 条目详情页：直接更新条目并保存数据库
      entry.binaries[fileName] = newBinary
      entry.touch(true, true)
      lifecycleScope.launch {
        KpaUtil.kdbHandlerService.saveOnly(true) { state ->
          if (state == DbSynUtil.STATE_SUCCEED) {
            fileBytes = CharsetDetector.stripBom(bytes)
            hadUtf8Bom = CharsetDetector.hasUtf8Bom(bytes)
            decodedText = text
            ToastUtils.showLong(ResUtil.getString(R.string.save_file_success, fileName))
            exitEditMode()
            decodeAndShow()
          } else {
            ToastUtils.showLong(ResUtil.getString(R.string.save_db_fail))
          }
        }
      }
      return
    }

    // 条目创建/编辑页：只更新缓存，随条目保存流程落库
    KpaUtil.scope.launch {
      CreateEntryModule.attrFlow.emit(AttrFileEvent(MODIFY, fileName, newBinary))
    }
    fileBytes = CharsetDetector.stripBom(bytes)
    hadUtf8Bom = CharsetDetector.hasUtf8Bom(bytes)
    decodedText = text
    ToastUtils.showLong(ResUtil.getString(R.string.save_file_success, fileName))
    exitEditMode()
    decodeAndShow()
  }
}
