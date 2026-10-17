/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.detail

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.net.Uri
import android.view.View
import android.view.ViewAnimationUtils
import androidx.core.animation.doOnEnd
import androidx.core.graphics.ColorUtils
import androidx.core.animation.doOnStart
import androidx.core.view.isGone
import androidx.core.view.isVisible
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.ScreenUtils
import com.keepassdroid.database.PwEntry
import com.keepassdroid.database.PwEntryV4
import com.keepassdroid.database.security.ProtectedBinary
import com.keepassdroid.database.security.ProtectedString
import com.keepassdroid.utils.Types
import com.keepassdroid.utils.UriUtil
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseApp
import com.lyy.keepassa.base.BaseModule
import com.lyy.keepassa.databinding.ActivityEntryDetailNewBinding
import com.lyy.keepassa.entity.EntryRecord
import com.lyy.keepassa.util.HitUtil
import com.lyy.keepassa.util.IconUtil
import com.lyy.keepassa.util.InterpolatorConstance
import com.lyy.keepassa.util.KdbUtil
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.widget.toPx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * 条目详情
 */
class EntryDetailModule : BaseModule() {
  companion object {
    private const val ANCHOR_COLOR_COUNT = 4
    private const val MIN_HUE_DISTANCE = 35f
    private val HUE_OFFSETS = intArrayOf(40, -40, 180)
  }

  private lateinit var pwEntry: PwEntry

  fun initEntry(pwEntry: PwEntry) {
    this.pwEntry = pwEntry
  }

  fun finishRevealAnim(ac: EntryDetailActivityNew) {
    val binding = ac.binding
    binding.root.post {
      val vAnim = AnimatorSet()
      val revealAnimal = ViewAnimationUtils.createCircularReveal(
        binding.root,
        ScreenUtils.getScreenWidth(),
        ScreenUtils.getScreenHeight(),
        max(ScreenUtils.getScreenWidth().toFloat(), ScreenUtils.getScreenHeight().toFloat()),
        0.toFloat()
      )
      val contentAnim1 = ObjectAnimator.ofFloat(binding.topAppBar, View.ALPHA, 1f, 0f)
      val contentAnim2 = ObjectAnimator.ofFloat(binding.clContentRoot, View.ALPHA, 1f, 0f)

      vAnim.duration = 400
      vAnim.doOnEnd {
        binding.groupContent.isGone = true
        binding.ivBlur.isGone = true
        ac.superFinish()
      }
      vAnim.playTogether(revealAnimal, contentAnim1, contentAnim2)
      vAnim.interpolator = InterpolatorConstance.easeOutCubic
      vAnim.start()
    }
  }

  fun startRevealAnim(binding: ActivityEntryDetailNewBinding) {
    binding.root.post {
      val vAnim = AnimatorSet()
      val revealAnimal = ViewAnimationUtils.createCircularReveal(
        binding.root,
        ScreenUtils.getScreenWidth(),
        ScreenUtils.getScreenHeight(),
        0.toFloat(),
        max(ScreenUtils.getScreenWidth().toFloat(), ScreenUtils.getScreenHeight().toFloat())
      )

      val contentAnim1 = ObjectAnimator.ofFloat(binding.topAppBar, View.ALPHA, 0f, 1f)
      val contentAnim2 = ObjectAnimator.ofFloat(binding.clContentRoot, View.ALPHA, 0f, 1f)

      vAnim.duration = 400
      vAnim.doOnStart {
        binding.topAppBar.alpha = 0f
        binding.clContentRoot.alpha = 0f
        binding.groupContent.isVisible = true
      }
      vAnim.playTogether(revealAnimal, contentAnim1, contentAnim2)
      vAnim.interpolator = InterpolatorConstance.easeInCubic
      vAnim.start()
    }
  }

  /**
   * get highlight color
   */
  fun getColor(
    context: Context,
    icon: Drawable
  ): Pair<Int, Int> {
    return with(Dispatchers.IO) {
      val temp =
        IconUtil.getBitmapFromDrawable(context, icon, 40.toPx())
      if (temp == null || temp.isRecycled) {
        return@with Pair(Color.WHITE, ResUtil.getColor(R.color.color_444E85DB))
      }
      val sw = Palette.from(temp)
        .maximumColorCount(16)
        .generate()

      val iconColor = when {
        sw.mutedSwatch != null -> sw.mutedSwatch!!.rgb
        sw.darkMutedSwatch != null -> sw.darkMutedSwatch!!.rgb
        sw.lightMutedSwatch != null -> sw.lightMutedSwatch!!.rgb
        sw.darkVibrantSwatch != null -> sw.darkVibrantSwatch!!.rgb
        sw.lightVibrantSwatch != null -> sw.lightVibrantSwatch!!.rgb
        sw.vibrantSwatch != null -> sw.vibrantSwatch!!.rgb
        else -> ResUtil.getColor(R.color.color_444E85DB)
      }

      val bgColor = if (KpaUtil.isNightMode()) {
        darkenForNight(iconColor)
      } else {
        sw.getLightMutedColor(iconColor)
      }

      return@with Pair(iconColor, bgColor)
    }
  }

  /**
   * 提取条目图标的多个主色，供动态毛玻璃背景的色斑使用
   */
  suspend fun getBgColors(context: Context): List<Int> = withContext(Dispatchers.IO) {
    val bitmap = IconUtil.getBitmapFromDrawable(
      context,
      IconUtil.getEntryIconDrawable(context, pwEntry),
      120.toPx()
    )
    val candidates = if (bitmap == null || bitmap.isRecycled) {
      listOf<Int>()
    } else {
      Palette.from(bitmap)
        .maximumColorCount(24)
        .clearFilters()
        .generate()
        .swatches
        .filter { it.population > 0 }
        .sortedByDescending { it.population }
        .map { it.rgb }
        .distinct()
        .map { boostForGlass(it) }
        .distinct()
    }
    // 同色相只留第一个：单色图标会抽出 4 个几乎相同的颜色，流动就看不出来了
    val colors = mutableListOf<Int>()
    for (color in candidates) {
      if (colors.size == ANCHOR_COLOR_COUNT) {
        break
      }
      if (colors.none { hueDistance(it, color) < MIN_HUE_DISTANCE }) {
        colors.add(color)
      }
    }
    padGlassColors(colors)
    colors.take(ANCHOR_COLOR_COUNT)
  }

  private fun hueDistance(color1: Int, color2: Int): Float {
    val hsl1 = FloatArray(3)
    val hsl2 = FloatArray(3)
    ColorUtils.colorToHSL(color1, hsl1)
    ColorUtils.colorToHSL(color2, hsl2)
    val distance = abs(hsl1[0] - hsl2[0])
    return min(distance, 360f - distance)
  }

  /**
   * 色斑要盖在半透明白 scrim 下面，提饱和度 + 压亮度区间，保证流动时颜色可见
   */
  private fun boostForGlass(color: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color, hsl)
    hsl[1] = (hsl[1] * 1.3f).coerceIn(0.35f, 0.85f)
    hsl[2] = hsl[2].coerceIn(0.45f, 0.60f)
    return ColorUtils.HSLToColor(hsl)
  }

  /**
   * 提取色不足 4 个时（灰度 / 单色图标），以已选中的颜色为基准轮流做色相偏移补齐，
   * 保证色斑之间有色相差，流动才看得出来
   */
  private fun padGlassColors(colors: MutableList<Int>) {
    if (colors.isEmpty()) {
      colors.add(0xFF4E85DB.toInt())
    }
    val seedCount = colors.size
    val hsl = FloatArray(3)
    var round = 0
    while (colors.size < ANCHOR_COLOR_COUNT && round < ANCHOR_COLOR_COUNT * HUE_OFFSETS.size) {
      ColorUtils.colorToHSL(colors[round % seedCount], hsl)
      hsl[0] = (hsl[0] + HUE_OFFSETS[round / seedCount % HUE_OFFSETS.size] + 360f) % 360f
      val color = ColorUtils.HSLToColor(hsl)
      if (!colors.contains(color)) {
        colors.add(color)
      }
      round++
    }
  }

  /**
   * 将颜色压暗 + 降饱和,适配夜间模式卡片背景。
   * 混合策略:比例压缩 + clamp,既保留 icon 间色相差异,又有最低保护。
   * L: *0.45,clamp [0.16, 0.30]
   * S: *0.55,clamp [0.10, 0.25]
   * H: 不动
   */
  private fun darkenForNight(color: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(color, hsl)
    hsl[2] = (hsl[2] * 0.45f).coerceIn(0.16f, 0.30f)
    hsl[1] = (hsl[1] * 0.55f).coerceIn(0.10f, 0.25f)
    return ColorUtils.HSLToColor(hsl)
  }

  /**
   * 保存附件到sd卡
   * @param saveUri 保存路径
   * @param source 需要保存的文件
   */
  fun saveAttachment(
    context: Context,
    saveUri: Uri,
    source: ProtectedBinary
  ) {
    viewModelScope.launch(Dispatchers.IO) {
      try {
        val byte = source.data.readBytes()
        val os = context.contentResolver.openOutputStream(saveUri)
        if (os != null) {
          os.write(byte, 0, byte.size)
          os.flush()
          os.close()
        }
        withContext(Dispatchers.Main) {
          val fileName = UriUtil.getFileNameFromUri(context, saveUri)
          HitUtil.toaskShort(context.getString(R.string.save_file_success, fileName))
        }
      } catch (e: Exception) {
        Timber.e(e)
      }
    }
  }

  /**
   * 保存打开记录
   */
  fun saveRecord() {
    if (BaseApp.dbRecord == null) {
      return
    }
    KpaUtil.scope.launch(Dispatchers.IO) {
      val dao = BaseApp.appDatabase.entryRecordDao()
      var record = dao.getRecord(Types.UUIDtoBytes(pwEntry.uuid), BaseApp.dbRecord!!.localDbUri)
      if (record == null) {
        record = EntryRecord(
          userName = pwEntry.username,
          title = pwEntry.title,
          uuid = Types.UUIDtoBytes(pwEntry.uuid),
          time = System.currentTimeMillis(),
          dbFileUri = BaseApp.dbRecord!!.localDbUri
        )
        dao.saveRecord(record)
      } else {
        record.title = pwEntry.title
        record.userName = pwEntry.username
        record.time = System.currentTimeMillis()
        dao.updateRecord(record)
      }
      KpaUtil.openEntryRecordFlow.emit(record)
    }
  }

  /**
   * 获取项目的属性字段，只有v4版本才有自定义属性字段
   */
  fun getV4EntryStr(entryV4: PwEntryV4): Map<String, ProtectedString> {
    return KdbUtil.filterCustomStr(entryV4)
  }
}