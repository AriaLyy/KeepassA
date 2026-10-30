/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import java.nio.charset.Charset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 附件文本编辑弹窗的字符编码探测/编解码契约。
 *
 * 优先级：BOM -> 严格 UTF-8 -> 无 BOM UTF-16 启发式(大量 0x00) -> GB18030 -> Latin-1 兜底。
 * Big5/Shift_JIS 与 GB18030 字节层面存在天然歧义,允许落到 GB18030,
 * 由用户在弹窗里手动切换编码兜底 —— 这里只钉住确定性的部分。
 */
class CharsetDetectorTest {

  private val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
  private val utf16LeBom = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
  private val utf16BeBom = byteArrayOf(0xFE.toByte(), 0xFF.toByte())

  // ---------- detect ----------

  @Test fun detect_ascii_isUtf8() {
    assertEquals("UTF-8", CharsetDetector.detect("hello keepassa".toByteArray()))
  }

  @Test fun detect_utf8Chinese_isUtf8() {
    assertEquals("UTF-8", CharsetDetector.detect("密码管理器note".toByteArray(Charset.forName("UTF-8"))))
  }

  @Test fun detect_utf8Bom_isUtf8() {
    val bytes = utf8Bom + "标题".toByteArray(Charset.forName("UTF-8"))
    assertEquals("UTF-8", CharsetDetector.detect(bytes))
    assertTrue(CharsetDetector.hasUtf8Bom(bytes))
  }

  @Test fun detect_utf16LeBom() {
    val bytes = utf16LeBom + "测试".toByteArray(Charset.forName("UTF-16LE"))
    assertEquals("UTF-16LE", CharsetDetector.detect(bytes))
  }

  @Test fun detect_utf16BeBom() {
    val bytes = utf16BeBom + "测试".toByteArray(Charset.forName("UTF-16BE"))
    assertEquals("UTF-16BE", CharsetDetector.detect(bytes))
  }

  @Test fun detect_gbkContent_fallsToGb18030() {
    // GB18030 是 GBK 超集,GBK 内容兜底命中 GB18030,展示不乱码
    val bytes = "密码管理器".toByteArray(Charset.forName("GBK"))
    assertEquals("GB18030", CharsetDetector.detect(bytes))
  }

  @Test fun detect_utf16NoBom_asciiHeavy_heuristic() {
    // 纯 ASCII 的无 BOM UTF-16LE:00 密集且首字节非 0
    val bytes = "hi".toByteArray(Charset.forName("UTF-16LE"))
    assertEquals("UTF-16LE", CharsetDetector.detect(bytes))
    // 纯 ASCII 的无 BOM UTF-16BE:首字节为 0
    val be = "hi".toByteArray(Charset.forName("UTF-16BE"))
    assertEquals("UTF-16BE", CharsetDetector.detect(be))
  }

  @Test fun detect_invalidEverywhere_fallsToLatin1() {
    // 0xFF 不是合法 UTF-8/GB18030 字节,只能 Latin-1 兜底
    assertEquals("ISO-8859-1", CharsetDetector.detect(byteArrayOf(0xFF.toByte(), 0xFF.toByte())))
  }

  @Test fun detect_empty_isUtf8() {
    assertEquals("UTF-8", CharsetDetector.detect(ByteArray(0)))
  }

  // ---------- stripBom ----------

  @Test fun stripBom_eachType() {
    val text = "ab".toByteArray()
    assertArrayEquals(text, CharsetDetector.stripBom(utf8Bom + text))
    assertArrayEquals(text, CharsetDetector.stripBom(utf16LeBom + text))
    assertArrayEquals(text, CharsetDetector.stripBom(utf16BeBom + text))
    assertArrayEquals(text, CharsetDetector.stripBom(text))
  }

  // ---------- encode 的 BOM 规则 ----------

  @Test fun encode_utf8_withoutBomByDefault() {
    val out = CharsetDetector.encode("hi", "UTF-8", keepUtf8Bom = false)
    assertArrayEquals("hi".toByteArray(Charset.forName("UTF-8")), out)
  }

  @Test fun encode_utf8_keepsBomWhenAsked() {
    val out = CharsetDetector.encode("hi", "UTF-8", keepUtf8Bom = true)
    assertArrayEquals(utf8Bom + "hi".toByteArray(Charset.forName("UTF-8")), out)
  }

  @Test fun encode_utf16_alwaysCarriesBom() {
    assertArrayEquals(
        utf16LeBom + "hi".toByteArray(Charset.forName("UTF-16LE")),
        CharsetDetector.encode("hi", "UTF-16LE", keepUtf8Bom = false)
    )
    assertArrayEquals(
        utf16BeBom + "hi".toByteArray(Charset.forName("UTF-16BE")),
        CharsetDetector.encode("hi", "UTF-16BE", keepUtf8Bom = false)
    )
  }

  @Test fun encode_gbk_noBom() {
    assertArrayEquals(
        "密码".toByteArray(Charset.forName("GBK")),
        CharsetDetector.encode("密码", "GBK", keepUtf8Bom = false)
    )
  }

  // ---------- roundtrip:探测->剥离->解码 / 编辑->编码 ----------

  @Test fun roundtrip_gbkFile_viewAndEdit() {
    val original = "密码管理器note123"
    val fileBytes = original.toByteArray(Charset.forName("GBK"))

    // 打开:探测编码并解码展示
    val charsetName = CharsetDetector.detect(fileBytes)
    val shown = String(CharsetDetector.stripBom(fileBytes), Charset.forName(charsetName))
    assertEquals(original, shown)

    // 编辑:改内容后按探测出的编码写回,重开应还原
    val edited = "$shown-edited"
    val saved = CharsetDetector.encode(edited, charsetName, keepUtf8Bom = false)
    val reopened = String(CharsetDetector.stripBom(saved), Charset.forName(CharsetDetector.detect(saved)))
    assertEquals(edited, reopened)
  }

  @Test fun roundtrip_utf8BomFile_preservedOnSave() {
    val original = "带BOM的文本"
    val fileBytes = utf8Bom + original.toByteArray(Charset.forName("UTF-8"))

    val charsetName = CharsetDetector.detect(fileBytes)
    assertEquals("UTF-8", charsetName)
    assertTrue(CharsetDetector.hasUtf8Bom(fileBytes))

    val saved = CharsetDetector.encode(original + "!", charsetName, keepUtf8Bom = true)
    assertTrue(CharsetDetector.hasUtf8Bom(saved))
    assertEquals("$original!", String(CharsetDetector.stripBom(saved), Charset.forName("UTF-8")))
  }

  // ---------- 候选编码必须都在运行环境可用 ----------

  @Test fun candidates_allSupported() {
    assertTrue(CharsetDetector.CHARSET_CANDIDATES.isNotEmpty())
    CharsetDetector.CHARSET_CANDIDATES.forEach {
      assertTrue("charset $it should be supported", Charset.isSupported(it))
    }
  }
}
