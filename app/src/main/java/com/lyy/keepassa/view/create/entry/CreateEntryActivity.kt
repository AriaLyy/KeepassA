/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.view.create.entry

import android.app.PendingIntent
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.coordinatorlayout.widget.CoordinatorLayout
import androidx.core.app.ActivityOptionsCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.alibaba.android.arouter.facade.annotation.Autowired
import com.alibaba.android.arouter.facade.annotation.Route
import com.alibaba.android.arouter.launcher.ARouter
import com.arialyy.frame.router.Routerfit
import com.arialyy.frame.util.ResUtil
import com.blankj.utilcode.util.BarUtils
import com.keepassdroid.database.PwGroupId
import com.keepassdroid.database.PwGroupIdV4
import com.keepassdroid.database.PwEntryV4
import com.keepassdroid.database.PwIconCustom
import com.keepassdroid.database.PwIconStandard
import com.lyy.keepassa.R
import com.lyy.keepassa.base.BaseActivity
import com.lyy.keepassa.databinding.ActivityEntryEditNewBinding
import com.lyy.keepassa.entity.AutoFillParam
import com.lyy.keepassa.entity.CommonState.DELETE
import com.lyy.keepassa.entity.GoogleOtpBean
import com.lyy.keepassa.entity.KeepassBean
import com.lyy.keepassa.entity.KeepassXcBean
import com.lyy.keepassa.entity.KpaIconType
import com.lyy.keepassa.entity.SimpleItemEntity
import com.lyy.keepassa.entity.TagBean
import com.lyy.keepassa.entity.TrayTotpBean
import com.lyy.keepassa.entity.toOtpStringMap
import com.lyy.keepassa.router.DialogRouter
import com.lyy.keepassa.util.GlassPalette
import com.lyy.keepassa.util.IconUtil
import com.lyy.keepassa.util.KdbUtil
import com.lyy.keepassa.util.KeepassAUtil
import com.lyy.keepassa.util.KpaUtil
import com.lyy.keepassa.util.coverStatusBar
import com.lyy.keepassa.util.doClick
import com.lyy.keepassa.util.handleBottomEdge
import com.lyy.keepassa.util.hasTOTP
import com.lyy.keepassa.util.loadImg
import com.lyy.keepassa.util.ThemeUtil
import com.lyy.keepassa.util.loadImgWithInset
import com.lyy.keepassa.util.takePermission
import com.lyy.keepassa.util.totp.OtpEnum
import com.lyy.keepassa.view.create.CreateCustomStrDialog
import com.lyy.keepassa.view.create.GeneratePassActivity
import com.lyy.keepassa.view.create.entry.CreateEnum.CREATE
import com.lyy.keepassa.view.create.entry.CreateEnum.MODIFY
import com.lyy.keepassa.view.dialog.AddMoreDialog
import com.lyy.keepassa.view.dialog.ChooseTagDialog
import com.lyy.keepassa.view.dialog.CreateTagDialog
import com.lyy.keepassa.view.dialog.TimeChangeDialog
import com.lyy.keepassa.view.dialog.otp.CreateOtpModule
import com.lyy.keepassa.view.dir.ChooseGroupActivity
import com.lyy.keepassa.view.launcher.LauncherActivity
import com.lyy.keepassa.widget.toPx
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.abs

/**
 * @Author laoyuyu
 * @Description
 * @Date 7:24 PM 2023/10/13
 **/
@Route(path = "/entry/create")
class CreateEntryActivity : BaseActivity<ActivityEntryEditNewBinding>() {
  companion object {
    const val KEY_ENTRY = "KEY_ENTRY"

    /**
     * 类型，1：新建条目，2：利用模版新建条目，3：编辑条目
     */
    const val KEY_TYPE = "KEY_IS_TYPE"
    const val IS_SHORTCUTS = "isShortcuts"
    const val PARENT_GROUP_ID = "PARENT_GROUP_ID"
    const val EXTRA_FINISH_WITH_RESULT = "EXTRA_FINISH_WITH_RESULT"

    /**
     * 数据库未解锁，保存数据时打开数据库，并保存
     */
    internal fun authAndSaveDb(
      context: Context,
      autoFillParam: AutoFillParam,
    ): IntentSender {
      val intent = Intent(context, CreateEntryActivity::class.java).also {
        it.putExtra(LauncherActivity.KEY_AUTO_FILL_PARAM, autoFillParam)
        it.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
      }
      return PendingIntent.getActivity(
        context,
        1,
        intent,
        PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
        .intentSender
    }
  }

  @Autowired(name = IS_SHORTCUTS)
  @JvmField
  var isShortcuts: Boolean = false

  @Autowired(name = KEY_TYPE)
  @JvmField
  var createEnum: CreateEnum = CREATE

  /**
   * 自动填充场景下,从 onSaveRequest 链路或解锁后 SaveEntityDelegate 传入的预填数据
   * (saveUserName / savePass),用于新建条目时自动回填用户名密码
   */
  @Autowired(name = LauncherActivity.KEY_AUTO_FILL_PARAM)
  @JvmField
  var autoFillParam: AutoFillParam? = null

  internal lateinit var module: CreateEntryModule
  private lateinit var createHandler: ICreateHandler
  private var isShowPass = false

  private var addMoreDialog: AddMoreDialog? = null
  private lateinit var addMoreData: ArrayList<SimpleItemEntity>

  private val getFileLauncher =
    registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      uri?.let {
        it.takePermission()
        module.addAttrFile(this, it)
      }
    }

  /**
   * 密码创建器
   */
  private val passGenerateLauncher =
    registerForActivityResult(object : ActivityResultContract<String?, String>() {
      override fun createIntent(context: Context, input: String?): Intent {
        return Intent(context, GeneratePassActivity::class.java)
      }

      override fun parseResult(resultCode: Int, intent: Intent?): String {
        return intent?.getStringExtra(GeneratePassActivity.DATA_PASS_WORD) ?: ""
      }
    }) {
      if (it.isEmpty()) {
        return@registerForActivityResult
      }
      binding.edPassword.setText(it)
      binding.tvConfirm.setText(it)
    }

  /**
   * 选择群组
   */
  private val chooseGroupLauncher =
    registerForActivityResult(object : ActivityResultContract<String?, PwGroupId?>() {
      override fun createIntent(context: Context, input: String?): Intent {
        return Intent(context, ChooseGroupActivity::class.java).apply {
          putExtra(ChooseGroupActivity.KEY_TYPE, ChooseGroupActivity.DATA_SELECT_GROUP)
        }
      }

      override fun parseResult(resultCode: Int, intent: Intent?): PwGroupId? {
        if (resultCode != Activity.RESULT_OK) return null
        val extra = intent?.getSerializableExtra(ChooseGroupActivity.DATA_PARENT)
        return extra as? PwGroupIdV4
      }
    }) {
      if (it == null) {
        Timber.w("chooseGroupLauncher callback: groupId is null, skip save")
        return@registerForActivityResult
      }
      module.updateEntryGroupIdAndSave(this, it as PwGroupIdV4)
    }

  fun launchGroupChoose() {
    chooseGroupLauncher.launch(null, ActivityOptionsCompat.makeSceneTransitionAnimation(this))
  }

  internal fun finishAfterEntrySave(saveSucceeded: Boolean) {
    val finishWithResult = intent.getBooleanExtra(EXTRA_FINISH_WITH_RESULT, false)
    if (CreateEntryCredentialResultPolicy.shouldReturnOk(finishWithResult, saveSucceeded)) {
      setResult(Activity.RESULT_OK)
    }
    finishAfterTransition()
  }

  /**
   * API 35 起交回父类：基类把「真实状态栏 inset」加在我们自己的 root padding 上
   * （root clipToPadding=false），玻璃层的负 margin 才抵得回来，同一个值再从
   * [onStatusBarInset] 送进来。空覆写会让 root 不下推——工具栏压到状态栏上，
   * 玻璃层与洗白带也整体错位一个状态栏高度。
   * API 35 以下仍留空：父类那条 ImmersionBar 的 statusBarColor 会把洗白带盖成实色横带，
   * 这条页靠布局里 topAppBar 的 24dp 兜底顶开状态栏。
   */
  override fun handleStatusBar() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
      super.handleStatusBar()
    }
  }

  override fun glassThroughStatusBar() = true

  override fun onStatusBarInset(statusBarPx: Int) {
    // root padding 已经顶开状态栏，XML 里那条 24dp 兜底 margin 撤掉，别叠两份
    binding.topAppBar.updateLayoutParams<LinearLayout.LayoutParams> { topMargin = 0 }
    setupGlassTopEdge(statusBarPx)
  }

  private fun handleEdge2Edge(){
    binding.btnAddMore.handleBottomEdge { view, i ->
      view.updateLayoutParams<CoordinatorLayout.LayoutParams> {
        bottomMargin = i + 16.toPx()
      }
      binding.scroll.updatePadding(bottom = i)
    }
  }

  /**
   * 玻璃层抬到状态栏底下 + 顶部洗白带盖住「状态栏 + 工具栏」，与主页同一配方
   * （见 [coverStatusBar]）。工具栏高度要 layout 后才知道，量到再补一次。
   */
  private fun setupGlassTopEdge(statusBarPx: Int) {
    binding.ivBlur.coverStatusBar(
      statusBarPx, binding.topAppBar.height,
      ThemeUtil.topWash(this), R.dimen.edit_top_wash_fade
    )
    binding.topAppBar.doOnLayout { bar ->
      binding.ivBlur.coverStatusBar(
        statusBarPx, bar.height,
        ThemeUtil.topWash(this), R.dimen.edit_top_wash_fade
      )
    }
  }

  /**
   * 玻璃背景 + 卡片涂色，与详情页同一配方（见 GlassPalette）。
   * 夜间模式不做玻璃背景（详情页定案），只上实色卡片。
   */
  private fun handleBg() {
    val night = KpaUtil.isNightMode()
    binding.ivBlur.isVisible = !night
    lifecycleScope.launch {
      if (!night) {
        binding.ivBlur.setColors(
          GlassPalette.glassColors(this@CreateEntryActivity, iconDrawableForPalette())
        )
      }
      applyCardTint(cardColorPair())
    }
  }

  /**
   * 当前图标对应的可提色 drawable；新建条目还没选图标时返回 null（退回固定色板）
   */
  private fun iconDrawableForPalette(): Drawable? {
    if (module.customIcon?.imageData?.isNotEmpty() == true) {
      return IconUtil.convertCustomIcon2Drawable(this, module.customIcon!!)
    }
    if (module.icon.iconId != 0) {
      return ResUtil.getDrawable(IconUtil.getIconById(module.icon.iconId))
    }
    return null
  }

  /**
   * 卡片底色只认自定义图标，标准图标走默认蓝——与详情页 setIcon 同一规则，
   * 否则同一个条目在详情页和编辑页的卡片颜色会不一致
   */
  private fun cardColorPair(): Pair<Int, Int> {
    val custom = module.customIcon
    return if (custom?.imageData?.isNotEmpty() == true) {
      GlassPalette.iconColorPair(
        this,
        IconUtil.convertCustomIcon2Drawable(this, custom)
      )
    } else {
      GlassPalette.defaultIconColors()
    }
  }

  private fun applyCardTint(colorPair: Pair<Int, Int>) {
    val (iconColor, nightCardColor) = colorPair
    val cards = arrayOf(binding.cardBase, binding.cardPass, binding.cardMore)
    val customCards = arrayOf<View>(binding.cardStr, binding.cardFile)
    if (KpaUtil.isNightMode()) {
      cards.forEach {
        it.setCardBackgroundColor(nightCardColor)
        it.strokeWidth = 0
      }
      customCards.forEach {
        it.setGlassCardTint(nightCardColor, Color.TRANSPARENT, 0)
      }
      return
    }
    // 与详情页同一配方：真半透明玻璃面板透出底色，宽而淡的白描边做过渡带
    val cardBg = ColorUtils.setAlphaComponent(
      ColorUtils.blendARGB(Color.WHITE, iconColor, 0.12f),
      158
    )
    cards.forEach {
      it.setCardBackgroundColor(cardBg)
      it.strokeWidth = 2.toPx()
      it.setStrokeColor(ColorStateList.valueOf(0x40FFFFFF.toInt()))
    }
    customCards.forEach {
      it.setGlassCardTint(cardBg, 0x40FFFFFF.toInt(), 2.toPx())
    }
  }

  override fun initData(savedInstanceState: Bundle?) {
    super.initData(savedInstanceState)
    ARouter.getInstance().inject(this)
    module = ViewModelProvider(this)[CreateEntryModule::class.java]
    module.autoFillParam = autoFillParam
    handleEdge2Edge()

    createHandler = if (createEnum == MODIFY) {
      ModifyEntryHandler(this)
    } else {
      CreateEntryHandler(this)
    }

    createHandler.bindData()

    handleBg()
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
      // 35 以下基类不下推 root、也没有 insets 回调：按旧 dimen 估一个状态栏高度先铺上
      setupGlassTopEdge(BarUtils.getStatusBarHeight())
    }
    handleTopBarLayout()
    handlePassLayout()
    handleIconClick()
    handlerAddMore()
    handlerUserLayout()
    handleTimeLayout()
    handleTagLayout()
    handleTotpLayout()
    handleStr()
    handleAttrFile()
  }

  private fun handleAttrFile() {
    lifecycleScope.launch {
      CreateEntryModule.attrFlow.collectLatest { bean ->

        if (bean.state != DELETE) {
          module.fileCacheMap[bean.key] = bean.file
          binding.cardFile.isVisible = true
          binding.cardFile.bindData(module.fileCacheMap)
          return@collectLatest
        }

        module.fileCacheMap.remove(bean.key)

        binding.cardFile.removeItem(bean.key)
      }
    }
  }

  private fun handleStr() {
    lifecycleScope.launch {
      CreateCustomStrDialog.CustomStrFlow.collectLatest { bean ->
        if (bean == null) {
          Timber.d("attr is null")
          return@collectLatest
        }
        if (bean.state != DELETE) {
          module.strCacheMap[bean.key] = bean.str
          binding.cardStr.isVisible = true
          binding.cardStr.bindDate(module.strCacheMap)
          checkAddMoreBtn()
          return@collectLatest
        }

        module.strCacheMap.remove(bean.key)

        if (!module.strCacheMap.hasTOTP()) {
          binding.rowOtp.isVisible = false
        }

        binding.cardStr.removeItem(bean.key)
        checkAddMoreBtn()
      }
    }
  }

  private fun handleTotpLayout() {
    fun startOtp() {
      binding.rowOtp.isVisible = true
      // 扫码/手动添加的 TOTP 先暂存在 strCacheMap，保存时才写入 pwEntry.strings。
      // 这里用临时克隆叠加 strCacheMap 计算，避免未保存时 getOtpPass 读不到新字段。
      val tempEntry = module.pwEntry.clone(true) as PwEntryV4
      module.strCacheMap.forEach { (key, value) ->
        tempEntry.strings[key] = value
      }
      KdbUtil.startAutoGetOtp(tempEntry, binding.pbRound, binding.edOtp)
    }

    lifecycleScope.launch {
      CreateOtpModule.otpFlow.collectLatest {
        val map = when (it.first) {
          OtpEnum.TRAY_TOTP -> (it.second as? TrayTotpBean)?.toOtpStringMap()
          OtpEnum.KEEPASSXC -> (it.second as? KeepassXcBean)?.toOtpStringMap()
          OtpEnum.GOOGLE_OTP -> (it.second as? GoogleOtpBean)?.toOtpStringMap()
          OtpEnum.KEEPASS -> (it.second as? KeepassBean)?.toOtpStringMap()
        }
        map?.let { strs ->
          strs.forEach { kv ->
            module.strCacheMap[kv.key] = kv.value
          }
          startOtp()
          binding.cardStr.bindDate(module.strCacheMap)
        }
        checkAddMoreBtn()
      }
    }
    if (module.strCacheMap.hasTOTP()) {
      startOtp()
    }
    // 初始就有 OTP 时（编辑已有条目），startOtp 在 handlerAddMore 的显隐检查之后才跑，需补一次
    checkAddMoreBtn()
    binding.edOtp.doClick {
      if (module.strCacheMap.hasTOTP()) {
        Routerfit.create(DialogRouter::class.java).showModifyOtpDialog(module.pwEntry.uuid)
        return@doClick
      }
      Routerfit.create(DialogRouter::class.java)
        .showCreateOtpDialog(module.pwEntry.title, module.pwEntry.username)
    }
  }

  private fun handlerUserLayout() {
    binding.edUser.threshold = 1 // 设置输入几个字符后开始出现提示 默认是2
    binding.edUser.setOnFocusChangeListener { _, hasFocus ->
      if (hasFocus) {
        binding.edUser.showDropDown()
      }
    }

    lifecycleScope.launch {
      CreateEntryModule.userNameFlow.collectLatest {
        if (it.isNullOrEmpty()) {
          return@collectLatest
        }
        binding.edUser.setAdapter(
          ArrayAdapter(
            this@CreateEntryActivity,
            R.layout.android_simple_dropdown_item_1line,
            it
          )
        )
      }
    }

    lifecycleScope.launch {
      module.getUserNameCache()
    }
  }

  private fun handleTimeLayout() {
    binding.edLoseTime.doClick {
      Routerfit.create(DialogRouter::class.java).showTimeChangeDialog()
    }

    lifecycleScope.launch {
      TimeChangeDialog.timeFlow.collectLatest { event ->
        if (event == null) {
          return@collectLatest
        }
        val time = "${event.year}/${event.month}/${event.dayOfMonth} ${event.hour}:${event.minute}"
        binding.edLoseTime.setText(time)
        binding.tlLoseTime.visibility = View.VISIBLE
        checkAddMoreBtn()
      }
    }
  }

  private fun handleTagLayout() {
    binding.edTag.doClick {
      Routerfit.create(DialogRouter::class.java).showChooseTagDialog(module.pwEntry)
    }

    lifecycleScope.launch {
      ChooseTagDialog.chooseTagFlow.collectLatest { tagBeanList ->
        val tagStrList = arrayListOf<String>()
        tagBeanList.forEach {
          tagStrList.add(it.tag)
        }
        val tags = tagStrList.joinToString(separator = ",")
        binding.edTag.setText(tags)
        binding.tlTag.visibility = View.VISIBLE
        checkAddMoreBtn()
      }
    }

    lifecycleScope.launch {
      CreateTagDialog.createTagFlow.collectLatest {
        Routerfit.create(DialogRouter::class.java)
          .showChooseTagDialog(module.pwEntry, if (it.isNullOrEmpty()) null else TagBean(it, true))
      }
    }
  }

  private fun handlerAddMore() {
    binding.btnAddMore.doClick {
      if (addMoreDialog == null) {
        addMoreData = module.getMoreItem(this)
        addMoreDialog = AddMoreDialog(addMoreData)
        addMoreDialog!!.setOnItemClickListener(object : AddMoreDialog.OnItemClickListener {
          override fun onItemClick(
            position: Int,
            item: SimpleItemEntity,
            view: View
          ) {
            when (item.icon) {
              R.drawable.ic_attr_str -> { // 自定义字段
                Routerfit.create(DialogRouter::class.java).showCreateCustomDialog()
              }

              R.drawable.ic_attr_file -> { // file
                changeFile()
              }

              R.drawable.ic_token_grey -> { // totp
                Routerfit.create(DialogRouter::class.java)
                  .showCreateOtpDialog(module.pwEntry.title, module.pwEntry.username)
              }

              R.drawable.ic_notice -> { // notice
                binding.tlNote.visibility = View.VISIBLE
                binding.tlNote.requestFocus()
              }

              R.drawable.ic_net -> { //url
                binding.tlUrl.visibility = View.VISIBLE
                binding.tlUrl.requestFocus()
              }

              R.drawable.ic_tag -> {
                Routerfit.create(DialogRouter::class.java).showChooseTagDialog(module.pwEntry)
              }

              R.drawable.ic_lose_time -> {
                Routerfit.create(DialogRouter::class.java).showTimeChangeDialog()
              }

            }
            checkAddMoreBtn()
            addMoreDialog!!.dismiss()
          }
        })
      }
      if (binding.tlLoseTime.isVisible) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_lose_time })
      }
      if (binding.cardStr.isVisible) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_attr_str })
      }
      if (binding.cardFile.isVisible) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_attr_file })
      }
      if (module.pwEntry.hasTOTP()) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_token_grey })
      }
      if (binding.tlTag.isVisible) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_tag })
      }
      if (binding.tlNote.isVisible) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_notice })
      }
      if (binding.tlUrl.isVisible) {
        addMoreData.remove(addMoreData.find { it.icon == R.drawable.ic_net })
      }
      addMoreDialog!!.notifyData()
      addMoreDialog!!.show(supportFragmentManager, "add_more_dialog")
    }

    checkAddMoreBtn()
  }

  private fun checkAddMoreBtn() {
    binding.cardMore.isVisible = binding.tlUrl.isVisible
      || binding.tlNote.isVisible
      || binding.rowOtp.isVisible
      || binding.tlTag.isVisible
      || binding.tlLoseTime.isVisible
    if (binding.tlLoseTime.isVisible
      && binding.cardStr.isVisible
      && binding.cardFile.isVisible
      && module.pwEntry.hasTOTP()
      && binding.tlTag.isVisible
      && binding.tlNote.isVisible
      && binding.tlUrl.isVisible
    ) {
      binding.btnAddMore.visibility = View.GONE
    } else {
      binding.btnAddMore.visibility = View.VISIBLE
    }
  }

  fun changeFile() {
    getFileLauncher.launch(arrayOf("*/*"))
  }

  /**
   * 标题栏
   */
  private fun handleTopBarLayout() {
    binding.topAppBar.title = createHandler.getTitle()
    toolbar = binding.topAppBar
    toolbar.setNavigationOnClickListener {
      finishAfterTransition()
    }
    toolbar.inflateMenu(R.menu.menu_entry_edit)

    toolbar.setOnMenuItemClickListener { item ->
      if (KeepassAUtil.instance.isFastClick()) {
        return@setOnMenuItemClickListener true
      }
      when (item.itemId) {
        R.id.save -> {
          createHandler.saveDb(module.pwEntry)
        }

        R.id.cancel -> {
          finishAfterTransition()
        }
      }

      true
    }
    binding.appBarLayout.addOnOffsetChangedListener { _, verticalOffset ->
      if (verticalOffset == 0) {
        binding.topAppBar.title = ""
        return@addOnOffsetChangedListener
      }
      if (abs(verticalOffset) >= binding.appBarLayout.totalScrollRange) {
        binding.topAppBar.title = createHandler.getTitle()
        return@addOnOffsetChangedListener
      }
    }
  }

  private fun handleIconClick() {
    fun showIconChangeDialog() {
      SelectIconDialog().show()
    }
    binding.ivIcon.doClick {
      showIconChangeDialog()
    }

    binding.tvEdit.doClick {
      showIconChangeDialog()
    }

    lifecycleScope.launch {
      SelectIconDialog.iconResultFlow.collectLatest {
        if (it.first == KpaIconType.DEFAULT) {
          module.icon = it.second as PwIconStandard
          module.customIcon = PwIconCustom.ZERO
          binding.ivIcon.loadImgWithInset(ResUtil.getDrawable(IconUtil.getIconById(module.icon.iconId)))
          handleBg()
          return@collectLatest
        }

        if (it.first == KpaIconType.CUSTOM) {
          module.customIcon = it.second as PwIconCustom
          binding.ivIcon.loadImgWithInset(
            IconUtil.convertCustomIcon2Drawable(
              this@CreateEntryActivity,
              module.customIcon!!
            )
          )
          handleBg()
          return@collectLatest
        }

        Timber.e("not support type: ${it.first}")
      }
    }
  }

  /**
   * 处理密码
   */
  private fun handlePassLayout() {
    binding.tlPass.endIconDrawable = ResUtil.getDrawable(R.drawable.ic_view_off)

    binding.tlPass.setEndIconOnClickListener {
      isShowPass = !isShowPass
      if (isShowPass) {
        binding.tlPass.endIconDrawable = ResUtil.getDrawable(R.drawable.ic_view)
        binding.tlConfirm.visibility = View.GONE
        binding.edPassword.inputType = InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
      } else {
        binding.tlPass.endIconDrawable =
          ResUtil.getDrawable(R.drawable.ic_view_off)
        binding.tlConfirm.visibility = View.VISIBLE
        binding.edPassword.inputType =
          InputType.TYPE_TEXT_VARIATION_PASSWORD or InputType.TYPE_CLASS_TEXT
      }
      // 将光标移动到最后
      binding.edPassword.setSelection(binding.edPassword.text?.length ?: 0)
      binding.edPassword.requestFocus()
    }
    binding.ivGeneratePw.setOnClickListener {
      passGenerateLauncher.launch(null, ActivityOptionsCompat.makeSceneTransitionAnimation(this))
    }
  }

  override fun setLayoutId(): Int {
    return R.layout.activity_entry_edit_new
  }
}
