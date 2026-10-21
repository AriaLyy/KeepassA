package com.lyy.keepassa.view.setting

import android.content.Context
import android.view.View
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.content.ContextCompat
import com.arialyy.frame.util.adapter.AbsHolder
import com.arialyy.frame.util.adapter.AbsRVAdapter
import com.google.android.material.card.MaterialCardView
import com.lyy.keepassa.R
import com.lyy.keepassa.util.ThemeUtil
import com.lyy.keepassa.util.loadImg

/**
 * 主题选择网格：卡片预览图与描边色都按各自主题的 attr 解析，
 * 这样一屏能同时看到几套主题真实的配色，而不是全用当前主题的颜色。
 */
class ThemePickerAdapter(
  context: Context,
  data: List<ThemeUtil.Spec>
) : AbsRVAdapter<ThemeUtil.Spec, ThemePickerAdapter.Holder>(context, data) {

  override fun getViewHolder(
    convertView: View?,
    viewType: Int
  ): Holder {
    return Holder(convertView!!)
  }

  override fun setLayoutId(type: Int): Int {
    return R.layout.item_theme_picker
  }

  override fun bindData(
    holder: Holder?,
    position: Int,
    item: ThemeUtil.Spec?
  ) {
    val spec = item!!
    val h = holder!!
    val themed = ThemeUtil.contextFor(context, spec)
    h.preview.loadImg(
      ThemeUtil.drawable(themed, R.attr.kpaThemePreview, R.drawable.theme_elk_launcher_bg)
    )
    h.name.text = themed.getString(spec.nameRes)
    val selected = spec == ThemeUtil.current(context)
    h.card.strokeWidth = dp(if (selected) 3f else 1f)
    h.card.strokeColor = if (selected) {
      ThemeUtil.color(themed, R.attr.kpaBrand, R.color.theme_elk_brand)
    } else {
      ContextCompat.getColor(context, R.color.home_entry_card_stroke)
    }
  }

  private fun dp(value: Float): Int =
    (value * context.resources.displayMetrics.density).toInt()

  class Holder(view: View) : AbsHolder(view) {
    val card: MaterialCardView = view.findViewById(R.id.card)
    val preview: AppCompatImageView = view.findViewById(R.id.ivPreview)
    val name: AppCompatTextView = view.findViewById(R.id.tvName)
  }
}
