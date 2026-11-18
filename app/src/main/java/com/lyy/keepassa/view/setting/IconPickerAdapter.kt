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
import com.lyy.keepassa.util.LauncherIconManager
import com.lyy.keepassa.util.ThemeUtil

/**
 * 图标选择网格：预览就是桌面图标本尊（adaptive 图资源直出），
 * 选中态用当前主题的品牌色描边。
 */
class IconPickerAdapter(
  context: Context,
  data: List<LauncherIconManager.Icon>
) : AbsRVAdapter<LauncherIconManager.Icon, IconPickerAdapter.Holder>(context, data) {

  override fun getViewHolder(
    convertView: View?,
    viewType: Int
  ): Holder {
    return Holder(convertView!!)
  }

  override fun setLayoutId(type: Int): Int {
    return R.layout.item_icon_picker
  }

  override fun bindData(
    holder: Holder?,
    position: Int,
    item: LauncherIconManager.Icon?
  ) {
    val icon = item!!
    val h = holder!!
    h.icon.setImageResource(icon.res)
    h.name.text = context.getString(icon.nameRes)
    val selected = icon == LauncherIconManager.currentIcon(context)
    h.card.strokeWidth = dp(if (selected) 3f else 1f)
    h.card.strokeColor = if (selected) {
      ThemeUtil.brand(context)
    } else {
      ContextCompat.getColor(context, R.color.home_entry_card_stroke)
    }
  }

  private fun dp(value: Float): Int =
    (value * context.resources.displayMetrics.density).toInt()

  class Holder(view: View) : AbsHolder(view) {
    val card: MaterialCardView = view.findViewById(R.id.card)
    val icon: AppCompatImageView = view.findViewById(R.id.ivIcon)
    val name: AppCompatTextView = view.findViewById(R.id.tvName)
  }
}
