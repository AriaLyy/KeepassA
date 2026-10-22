/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */


package com.lyy.keepassa.view.dialog;

import android.content.res.AssetManager;
import android.os.Looper;
import android.view.ViewGroup;
import android.view.WindowManager;
import androidx.fragment.app.DialogFragment;
import com.alibaba.android.arouter.facade.annotation.Route;
import com.lyy.keepassa.R;
import com.lyy.keepassa.base.BaseApp;
import com.lyy.keepassa.base.BaseDialog;
import com.lyy.keepassa.databinding.DialogLoadingBinding;
import java.io.IOException;
import timber.log.Timber;

/**
 * Created by AriaL on 2017/12/15.
 */
@Route(path = "/dialog/loading")
public class LoadingDialog extends BaseDialog<DialogLoadingBinding> {


  @Override protected void initData() {
    super.initData();
    setStyle(DialogFragment.STYLE_NORMAL, R.style.FullScreenDialogTheme);
    getDialog().getWindow()
        .setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);

    setCancelable(false);
    // 布局自己已经画了 loading_mask 遮罩，窗口再叠一层默认 0.6 的 dim 会把底下页面压成近黑
    getDialog().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
    try {
      getBinding().anim.setAnimation(
          requireContext().getAssets().open("loadingAnimation.json", AssetManager.ACCESS_STREAMING),
          "LottieCache");
    } catch (IOException e) {
      Timber.e(e);
    }
  }

  @Override
  protected int setLayoutId() {
    return R.layout.dialog_loading;
  }

  public void dismiss(long delay) {
    if (delay <= 0) {
      dismissNowOnMain();
      return;
    }
    BaseApp.handler.postDelayed(this::dismissImmediately, delay);
  }

  private void dismissNowOnMain() {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      dismissImmediately();
      return;
    }
    BaseApp.handler.post(this::dismissImmediately);
  }

  private void dismissImmediately() {
    try {
      dismissAllowingStateLoss();
    } catch (Exception e) {
      Timber.e(e);
    }
  }
}
