package com.lyy.keepassa.util

import android.content.Context
import android.view.ContextThemeWrapper
import androidx.annotation.AttrRes
import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.annotation.StyleRes
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import com.arialyy.frame.core.AbsFrame
import com.lyy.keepassa.R

/**
 * @Author laoyuyu
 * @Description 应用内可切换的主题包：色板与图片都挂在主题属性上，页面只认 ?attr
 * @Date 14:12 2024/9/13
 **/
object ThemeUtil {

  /**
   * 主题变体。清单里给个别 Activity 挂了专用窗口样式（对话框式、无转场、启动页），
   * 换主题时要连窗口属性一起换，否则这些页的窗口行为跟着变。
   */
  enum class Variant { BASE, SPLASH, DIALOG, NO_ANIM }

  enum class Spec(
    val id: String,
    @StringRes val nameRes: Int,
    val variants: Map<Variant, Int>
  ) {
    ELK(
      "elk",
      R.string.theme_pkg_elk,
      mapOf(
        Variant.BASE to R.style.Theme_Kpa_Elk,
        Variant.SPLASH to R.style.Theme_Kpa_Elk_Splash,
        Variant.DIALOG to R.style.Theme_Kpa_Elk_Dialog,
        Variant.NO_ANIM to R.style.Theme_Kpa_Elk_NoAnim
      )
    ),
    SEA(
      "sea",
      R.string.theme_pkg_sea,
      mapOf(
        Variant.BASE to R.style.Theme_Kpa_Sea,
        Variant.SPLASH to R.style.Theme_Kpa_Sea_Splash,
        Variant.DIALOG to R.style.Theme_Kpa_Sea_Dialog,
        Variant.NO_ANIM to R.style.Theme_Kpa_Sea_NoAnim
      )
    ),
    FOX(
      "fox",
      R.string.theme_pkg_fox,
      mapOf(
        Variant.BASE to R.style.Theme_Kpa_Fox,
        Variant.SPLASH to R.style.Theme_Kpa_Fox_Splash,
        Variant.DIALOG to R.style.Theme_Kpa_Fox_Dialog,
        Variant.NO_ANIM to R.style.Theme_Kpa_Fox_NoAnim
      )
    );

    companion object {

      fun fromId(id: String?): Spec = entries.firstOrNull { it.id == id } ?: ELK
    }
  }

  val themes: List<Spec> get() = Spec.entries.toList()

  fun current(context: Context): Spec =
    Spec.fromId(prefs(context).getString(context.getString(R.string.set_key_theme_pkg), null))

  fun saveTheme(context: Context, spec: Spec) {
    prefs(context).edit()
      .putString(context.getString(R.string.set_key_theme_pkg), spec.id)
      .apply()
    // 桌面图标跟着主题走。幂等：状态已一致时不会产生任何组件写入
    LauncherIconManager.syncTheme(context, spec.id)
  }

  @StyleRes
  fun themeRes(context: Context, variant: Variant = Variant.BASE): Int =
    current(context).variants[variant] ?: current(context).variants.getValue(Variant.BASE)

  /**
   * 主题选择器要同时预览好几套，不能用页面自己的主题上下文，
   * 临时套上各主题的样式再解析属性。
   */
  fun contextFor(context: Context, spec: Spec, variant: Variant = Variant.BASE): Context =
    ContextThemeWrapper(context, spec.variants.getValue(variant))

  /**
   * 换主题后重刷在栈的所有页面。和语言切换同一套路：先出栈再 recreate，
   * 只 recreate 会让 AbsFrame 的栈里留着旧实例。
   */
  fun reloadActivities() {
    val app = com.lyy.keepassa.base.BaseApp.APP
    app.setTheme(themeRes(app, Variant.BASE))
    for (ac in AbsFrame.getInstance().activityStack.toList()) {
      AbsFrame.getInstance().removeActivity(ac)
      ac.recreate()
    }
  }

  @ColorInt
  fun color(context: Context, @AttrRes attr: Int, @ColorRes fallback: Int): Int {
    val ta = context.theme.obtainStyledAttributes(intArrayOf(attr))
    return try {
      ta.getColor(0, ContextCompat.getColor(context, fallback))
    } finally {
      ta.recycle()
    }
  }

  @DrawableRes
  fun drawable(context: Context, @AttrRes attr: Int, @DrawableRes fallback: Int): Int {
    val ta = context.theme.obtainStyledAttributes(intArrayOf(attr))
    return try {
      ta.getResourceId(0, fallback)
    } finally {
      ta.recycle()
    }
  }

  @ColorInt
  fun brand(context: Context): Int = color(context, R.attr.kpaBrand, R.color.theme_elk_brand)

  @ColorInt
  fun brandText(context: Context): Int =
    color(context, R.attr.kpaBrandText, R.color.theme_elk_link)

  @ColorInt
  fun brandShell(context: Context): Int =
    color(context, R.attr.kpaBrandShell, R.color.theme_elk_shell)

  @ColorInt
  fun brandShellStrong(context: Context): Int =
    color(context, R.attr.kpaBrandShellStrong, R.color.theme_elk_shell_strong)

  @ColorInt
  fun topWash(context: Context): Int =
    color(context, R.attr.kpaTopWash, R.color.theme_elk_top_wash)

  @ColorInt
  fun glassScrim(context: Context): Int =
    color(context, R.attr.kpaGlassScrim, R.color.theme_elk_glass_scrim)

  @DrawableRes
  fun getThemeMainBg(context: Context): Int =
    drawable(context, R.attr.kpaMainBg, R.drawable.theme_elk_main_bg)

  @DrawableRes
  fun getThemeLauncherBg(context: Context): Int =
    drawable(context, R.attr.kpaLauncherBg, R.drawable.theme_elk_launcher_bg)

  /**
   * 主屏流动底色的色斑，和下拉刷新指示器用同一组品牌色。
   * 整屏统一，不按条目图标抽色：详情页整页只从单个条目图标取色，
   * 列表一屏十几张不同品牌 logo 逐行抽色会直接糊成彩虹列表。
   */
  fun getGlassBgColors(context: Context): List<Int> = listOf(
    color(context, R.attr.kpaGlassBlob1, R.color.theme_elk_blob_1),
    color(context, R.attr.kpaGlassBlob2, R.color.theme_elk_blob_2),
    color(context, R.attr.kpaGlassBlob3, R.color.theme_elk_blob_3)
  )

  private fun prefs(context: Context) =
    // Application.attachBaseContext 阶段 applicationContext 尚未挂上，回退调用方 context，
    // 否则启动即 NPE（getPackageName() on null）
    PreferenceManager.getDefaultSharedPreferences(context.applicationContext ?: context)
}
