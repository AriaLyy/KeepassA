/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.create

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.CompoundButton
import android.widget.CompoundButton.OnCheckedChangeListener
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.slider.Slider
import com.google.android.material.slider.Slider.OnSliderTouchListener
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.databinding.ActivityGeneratePassNewBinding
import com.lyy.keepassa.util.ClipboardUtil
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.PasswordBuildUtil
import com.lyy.keepassa.util.doClick
import kotlin.math.ln

/**
 * 密码生成器
 */
class GeneratePassActivity : BaseActivity<ActivityGeneratePassNewBinding>(),
  OnCheckedChangeListener {

  private lateinit var generater: PasswordBuildUtil
  private var passLen = DEFAULT_PASS_LEN

  companion object {
    const val DATA_PASS_WORD = "DATA_PASS_WORD"
    private const val MIN_PASS_LEN = 4
    private const val MAX_PASS_LEN = 128
    private const val DEFAULT_PASS_LEN = 16

    // 各字符集池大小，与 PasswordBuildUtil 保持一致
    private const val POOL_UPPER = 26
    private const val POOL_LOWER = 26
    private const val POOL_NUM = 10
    private const val POOL_SYMBOL = 23
    private const val POOL_BRACKET = 8
    private const val POOL_SPACE = 1
  }

  override fun setLayoutId(): Int {
    return R.layout.activity_generate_pass_new
  }

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    toolbar.title = getString(R.string.pass_generater)
    toolbar.inflateMenu(R.menu.menu_password)

    toolbar.setOnMenuItemClickListener { item ->

      when (item.itemId) {
        R.id.enter -> {
          val intent = Intent()
          intent.putExtra(DATA_PASS_WORD, binding.tvPass.text.toString().trim())
          setResult(Activity.RESULT_OK, intent)
          finishAfterTransition()
        }
      }
      true
    }

    generater = PasswordBuildUtil.getInstance()

    // 先设默认态，再挂监听，避免初始化时重复触发
    binding.scUAZ.isChecked = true
    binding.scLAZ.isChecked = true
    binding.scNum.isChecked = true
    binding.scCh.isChecked = true
    binding.edPassLen.setText("$DEFAULT_PASS_LEN")

    binding.scUAZ.setOnCheckedChangeListener(this)
    binding.scLAZ.setOnCheckedChangeListener(this)
    binding.scNum.setOnCheckedChangeListener(this)
    binding.scCh.setOnCheckedChangeListener(this)
    binding.scBracketChar.setOnCheckedChangeListener(this)
    binding.scSpace.setOnCheckedChangeListener(this)

    bindToggleRow(binding.rowUAZ, binding.scUAZ)
    bindToggleRow(binding.rowLAZ, binding.scLAZ)
    bindToggleRow(binding.rowNum, binding.scNum)
    bindToggleRow(binding.rowCh, binding.scCh)
    bindToggleRow(binding.rowBracket, binding.scBracketChar)
    bindToggleRow(binding.rowSpace, binding.scSpace)

    binding.slider.addOnSliderTouchListener(object : OnSliderTouchListener {
      override fun onStartTrackingTouch(slider: Slider) {
      }

      override fun onStopTrackingTouch(slider: Slider) {
        passLen = slider.value.toInt()
        if (binding.edPassLen.text.toString() != "$passLen") {
          binding.edPassLen.setText("$passLen")
        }
        generatePass(passLen)
      }
    })

    binding.edPassLen.doAfterTextChanged { text ->
      val len = text?.toString()?.toIntOrNull() ?: return@doAfterTextChanged
      val clamped = len.coerceIn(MIN_PASS_LEN, MAX_PASS_LEN)
      if (clamped != len) {
        binding.edPassLen.setText("$clamped")
        return@doAfterTextChanged
      }
      passLen = clamped
      if (binding.slider.value != clamped.toFloat()) {
        binding.slider.value = clamped.toFloat()
      }
      generatePass(passLen)
    }

    binding.ivRefresh.doClick {
      if (checkParamsIsInvalid()) {
        HitUtil.toaskShort(getString(R.string.error_genera_params))
        return@doClick
      }
      generatePass(passLen)
    }

    binding.ivCopy.doClick {
      if (checkParamsIsInvalid()) {
        HitUtil.toaskShort(getString(R.string.error_genera_params))
        return@doClick
      }
      ClipboardUtil.get()
        .copyDataToClip(binding.tvPass.text.toString())
    }

    generatePass(passLen)

    binding.slider.setLabelFormatter {
      "${it.toInt()}"
    }
  }

  private fun bindToggleRow(row: View, switch: CompoundButton) {
    row.setOnClickListener { switch.toggle() }
  }

  /**
   * 检查密码生成条件
   * @return true: 条件无效
   */
  private fun checkParamsIsInvalid(): Boolean {
    return !binding.scUAZ.isChecked
      && !binding.scLAZ.isChecked
      && !binding.scNum.isChecked
      && !binding.scCh.isChecked
      && !binding.scBracketChar.isChecked
      && !binding.scSpace.isChecked
  }

  /**
   * 生产密码
   * @param len 密码长度
   */
  private fun generatePass(len: Int): String {
    if (checkParamsIsInvalid()) {
      binding.tvPass.text = ""
      updateStrengthView(false, 0.0)
      return ""
    }
    generater.clear()
    if (binding.scUAZ.isChecked) {
      generater.addUpChar()
    }
    if (binding.scLAZ.isChecked) {
      generater.addLowerChar()
    }
    if (binding.scNum.isChecked) {
      generater.addNumChar()
    }
    if (binding.scCh.isChecked) {
      generater.addMinus()
      generater.addUnderline()
      generater.addSymbolChar()
    }
    if (binding.scSpace.isChecked) {
      generater.addSpaceChar()
    }
    if (binding.scBracketChar.isChecked) {
      generater.addBracketChar()
    }

    val pass = generater.builder(len)
    binding.tvPass.text = pass
    updateStrengthView(true, calcEntropy(len))
    return pass
  }

  /**
   * 熵（bit）= len * log2(字符池)，<45 弱，<70 一般，其余强
   */
  private fun calcEntropy(len: Int): Double {
    var pool = 0
    if (binding.scUAZ.isChecked) pool += POOL_UPPER
    if (binding.scLAZ.isChecked) pool += POOL_LOWER
    if (binding.scNum.isChecked) pool += POOL_NUM
    if (binding.scCh.isChecked) pool += POOL_SYMBOL
    if (binding.scBracketChar.isChecked) pool += POOL_BRACKET
    if (binding.scSpace.isChecked) pool += POOL_SPACE
    if (pool <= 1) {
      return 0.0
    }
    return len * ln(pool.toDouble()) / ln(2.0)
  }

  private fun updateStrengthView(visible: Boolean, entropy: Double) {
    val (colorRes, labelRes) = when {
      entropy < 45 -> R.color.strength_weak to R.string.strength_weak
      entropy < 70 -> R.color.strength_fair to R.string.strength_fair
      else -> R.color.strength_strong to R.string.strength_strong
    }
    val color = ContextCompat.getColor(this, colorRes)
    binding.tvStrength.setText(labelRes)
    binding.tvStrength.setTextColor(color)
    binding.strengthBar.setIndicatorColor(color)
    binding.strengthBar.trackColor = ColorUtils.setAlphaComponent(color, 60)
    binding.strengthBar.setProgressCompat(entropy.coerceAtMost(100.0).toInt(), true)
    val visibility = if (visible) View.VISIBLE else View.INVISIBLE
    binding.strengthBar.visibility = visibility
    binding.tvStrength.visibility = visibility
  }

  override fun onCheckedChanged(
    buttonView: CompoundButton,
    isChecked: Boolean
  ) {
    generatePass(passLen)
  }
}
