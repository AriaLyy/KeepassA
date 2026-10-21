package com.lyy.keepassa.view.main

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
 * 主题引导里的横滑预览：每张卡按它自己主题的 attr 取图和描边色，
 * 所以三套主题能同时看到真实配色。
 */
class ThemeGuideAdapter(
  context: Context,
  data: List<ThemeUtil.Spec>
) : AbsRVAdapter<ThemeUtil.Spec, ThemeGuideAdapter.Holder>(context, data) {

  override fun getViewHolder(
    convertView: View?,
    viewType: Int
  ): Holder {
    return Holder(convertView!!)
  }

  override fun setLayoutId(type: Int): Int {
    return R.layout.item_theme_guide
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
    val using = spec == ThemeUtil.current(context)
    h.using.visibility = if (using) View.VISIBLE else View.GONE
    h.card.strokeWidth = dp(if (using) 3f else 1f)
    h.card.strokeColor = if (using) {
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
    val using: AppCompatTextView = view.findViewById(R.id.tvUsing)
  }
}
