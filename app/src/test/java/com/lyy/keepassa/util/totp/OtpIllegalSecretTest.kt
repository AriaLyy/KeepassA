/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util.totp

import com.keepassdroid.database.PwEntryV4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * TOTP 密钥含 Base32 非法字符（如 "_"，用户粘贴密钥常见污染）时，
 * 详情页必须按「无 OTP」降级而不是崩掉整个 Activity
 * （Crashlytics e23ace02，100017 生产包两用户 4 崩）。
 */
class OtpIllegalSecretTest {

  private fun entryWithSecret(secret: String): PwEntryV4 = PwEntryV4().apply {
    setString(ComposeKeepass.TimeOtp_Secret_Base32, secret, false)
  }

  @Test fun legalSecret_stillGeneratesCode() {
    val pass = OtpUtil.getOtpPass(entryWithSecret("JBSWY3DPEHPK3PXP"))
    assertNotNull("合法密钥必须仍能算出验证码", pass.second)
  }

  @Test fun illegalChar_returnsNoOtpInsteadOfThrowing() {
    val pass = OtpUtil.getOtpPass(entryWithSecret("JBSW_Y3DPEHPK3PXP"))
    assertEquals(Pair(-1, null), pass)
  }
}
