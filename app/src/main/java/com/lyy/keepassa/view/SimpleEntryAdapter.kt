/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view

import android.content.Context
import android.graphics.Paint
import android.view.View
import android.widget.TextView
import androidx.appcompat.widget.AppCompatImageView
import com.arialyy.frame.util.adapter.AbsHolder
import com.arialyy.frame.util.adapter.AbsRVAdapter
import com.keepassdroid.database.PwEntry
import com.keepassdroid.database.PwEntryV4
import com.keepassdroid.database.PwGroup
import com.lyy.keepassa.R
import com.lyy.keepassa.entity.EntryType
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.util.IconUtil
import com.lyy.keepassa.util.hasTOTP
import com.lyy.keepassa.util.loadImg
import com.lyy.keepassa.view.SimpleEntryAdapter.Holder
import com.lyy.keepassa.widget.CountdownView
import java.util.Date

/**
 * list适配器
 */
class SimpleEntryAdapter(
  context: Context,
  data: List<SimpleItemEntity>
) : AbsRVAdapter<SimpleItemEntity, Holder>(context, data) {

  override fun getViewHolder(
    convertView: View?,
    viewType: Int
  ): Holder {
    return Holder(convertView!!)
  }

  override fun setLayoutId(type: Int): Int {
    return R.layout.item_entry
  }

  override fun bindData(
    holder: Holder,
    position: Int,
    item: SimpleItemEntity
  ) {
    var isExpired = false
    var hasTotp = false

    if (item.obj is PwGroup) {
      IconUtil.setGroupIcon(context, item.obj as PwGroup, holder.icon)
    } else if (item.obj is PwEntry) {
      val entry = item.obj as PwEntry
      IconUtil.setEntryIcon(entry, holder.icon)
      isExpired = entry.isExpired()
      hasTotp = (entry as? PwEntryV4)?.hasTOTP() == true
      val paint = holder.title.paint
      if (isExpired) {
        paint.flags = Paint.STRIKE_THRU_TEXT_FLAG
        paint.isAntiAlias = true
      } else {
        paint.flags = 0
      }
    } else if (item.obj == EntryType.TYPE_COLLECTION) {
      holder.icon.loadImg(item.icon)
    }

    holder.title.text = item.title
    holder.des.text = item.subTitle
    holder.des.visibility = if (item.subTitle.isBlank()) View.GONE else View.VISIBLE
    holder.expBadge.visibility = if (isExpired) View.VISIBLE else View.GONE
    holder.otpRing.visibility = if (hasTotp) View.VISIBLE else View.GONE
    holder.trail.visibility =
      if (isExpired || hasTotp) View.VISIBLE else View.GONE

    holder.hasTotp = hasTotp
    if (hasTotp) {
      holder.startRing()
    }
  }

  /**
   * CountdownView 在 onDetachedFromWindow 里会 cancel 掉自己的动画，
   * 所以这里只需把 running 标记复位，重新 attach 时再拉起，不会出现两个动画叠加。
   */
  override fun onViewAttachedToWindow(holder: Holder) {
    super.onViewAttachedToWindow(holder)
    if (holder.hasTotp) {
      holder.startRing()
    }
  }

  override fun onViewDetachedFromWindow(holder: Holder) {
    super.onViewDetachedFromWindow(holder)
    holder.ringRunning = false
  }

  class Holder(view: View) : AbsHolder(view) {
    val icon: AppCompatImageView = view.findViewById(R.id.icon)
    val title: TextView = view.findViewById(R.id.title)
    val des: TextView = view.findViewById(R.id.des)
    val trail: View = view.findViewById(R.id.trail)
    val expBadge: TextView = view.findViewById(R.id.exp_badge)
    val otpRing: CountdownView = view.findViewById(R.id.otp_ring)
    var hasTotp = false
    var ringRunning = false

    fun startRing() {
      if (ringRunning) {
        return
      }
      ringRunning = true
      // 列表只显示倒计时环不显示令牌本身，避免主屏长期明文暴露时效性凭证
      otpRing.startAnim(true) {}
    }
  }
}

private fun PwEntry.isExpired(): Boolean {
  val time = expiryTime ?: return false
  return expires() && time.before(Date(System.currentTimeMillis()))
}

