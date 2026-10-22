package com.lyy.keepassa.view.main.chain

import com.arialyy.frame.router.Routerfit
import com.lyy.keepassa.base.KeyConstance
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.util.CommonKVStorage
import com.lyy.keepassa.util.isDestroy
import org.joda.time.DateTime
import org.joda.time.Days
import timber.log.Timber
import kotlin.math.abs

/**
 * 每日提示：一天最多弹一次，内容在 TipsDialog 里按天轮换。
 * 用户勾选“不再显示”后永久跳过；没轮到弹的日子放行给后面的弹窗链。
 */
class TipChain : IMainDialogInterceptor {
  override fun intercept(chain: DialogChain): MainDialogResponse {
    val activity = chain.activity
    if (activity.isDestroy()) {
      Timber.i("activity 已经销毁")
      return MainDialogResponse(MainDialogResponse.RESPONSE_BREAK)
    }

    val dontShowTip = CommonKVStorage.getBoolean(KeyConstance.KEY_DONT_SHOW_TIP, false)
    val lastStartTime = CommonKVStorage.getLong(KeyConstance.KEY_LAST_TIP_START_TIME, 0L)
    val diffDay = abs(Days.daysBetween(DateTime.now(), DateTime(lastStartTime)).days)
    Timber.d("TipChain, dontShowTip = $dontShowTip, lastStartTime = $lastStartTime, diffDay = $diffDay")

    if (dontShowTip || diffDay < 1) {
      return chain.proceed(activity)
    }

    CommonKVStorage.put(KeyConstance.KEY_LAST_TIP_START_TIME, System.currentTimeMillis())
    Routerfit.create(DialogRouter::class.java).showTipDialog()
    return MainDialogResponse(MainDialogResponse.RESPONSE_OK)
  }
}
