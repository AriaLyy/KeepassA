/*
 * Copyright (C) 2020 AriaLyy(https://github.com/AriaLyy/KeepassA)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, you can obtain one at http://mozilla.org/MPL/2.0/.
 */
package com.lyy.keepassa.util

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/**
 * 附件文本的字符编码探测与编解码。
 *
 * 供附件文本编辑弹窗使用，契约由 CharsetDetectorTest 钉住：
 * - detect：BOM -> 严格 UTF-8 -> 无 BOM UTF-16 启发式(大量 0x00) -> GB18030 -> Latin-1 兜底
 * - encode：UTF-16 系列统一带 BOM；UTF-8 仅在原文有 BOM 时保留；其余编码无 BOM
 */
object CharsetDetector {

  /**
   * 常用字符编码候选，GBK 在 Android 上由 GB18030 别名提供
   */
  val CHARSET_CANDIDATES = arrayOf(
      "UTF-8", "GBK", "GB18030", "Big5", "Shift_JIS", "EUC-KR",
      "UTF-16LE", "UTF-16BE", "ISO-8859-1"
  )

  private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
  private val UTF16LE_BOM = byteArrayOf(0xFF.toByte(), 0xFE.toByte())
  private val UTF16BE_BOM = byteArrayOf(0xFE.toByte(), 0xFF.toByte())

  /**
   * 探测字节序列的字符编码。
   *
   * 0x00 密度启发式必须先于严格 UTF-8：纯 ASCII 的 UTF-16 字节全部 < 0x80，
   * 恒能通过严格 UTF-8 校验，放在后面就永远轮不到。
   */
  fun detect(bytes: ByteArray): String {
    if (startsWith(bytes, UTF8_BOM)) return "UTF-8"
    if (startsWith(bytes, UTF16LE_BOM)) return "UTF-16LE"
    if (startsWith(bytes, UTF16BE_BOM)) return "UTF-16BE"
    if (bytes.size >= 4 && bytes.count { it == 0.toByte() } > bytes.size / 4) {
      return if (bytes[0] == 0.toByte()) "UTF-16BE" else "UTF-16LE"
    }
    if (decodeStrict(bytes, "UTF-8")) return "UTF-8"
    if (decodeStrict(bytes, "GB18030")) return "GB18030"
    return "ISO-8859-1"
  }

  fun hasUtf8Bom(bytes: ByteArray): Boolean {
    return startsWith(bytes, UTF8_BOM)
  }

  /**
   * 剥离文件头的 BOM 字节
   */
  fun stripBom(bytes: ByteArray): ByteArray {
    return when {
      startsWith(bytes, UTF8_BOM) -> bytes.copyOfRange(UTF8_BOM.size, bytes.size)
      startsWith(bytes, UTF16LE_BOM) -> bytes.copyOfRange(UTF16LE_BOM.size, bytes.size)
      startsWith(bytes, UTF16BE_BOM) -> bytes.copyOfRange(UTF16BE_BOM.size, bytes.size)
      else -> bytes
    }
  }

  /**
   * 按指定编码编码文本；UTF-16 系列统一带 BOM，UTF-8 仅在原文有 BOM 时保留
   */
  fun encode(text: String, charsetName: String, keepUtf8Bom: Boolean): ByteArray {
    val body = text.toByteArray(Charset.forName(charsetName))
    return when (charsetName) {
      "UTF-16LE" -> UTF16LE_BOM + body
      "UTF-16BE" -> UTF16BE_BOM + body
      "UTF-8" -> if (keepUtf8Bom) UTF8_BOM + body else body
      else -> body
    }
  }

  /**
   * 严格解码校验，用于编码探测
   */
  private fun decodeStrict(bytes: ByteArray, charsetName: String): Boolean {
    return try {
      val decoder = Charset.forName(charsetName).newDecoder()
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
      decoder.decode(ByteBuffer.wrap(bytes))
      true
    } catch (e: Exception) {
      false
    }
  }

  private fun startsWith(bytes: ByteArray, prefix: ByteArray): Boolean {
    if (bytes.size < prefix.size) return false
    for (i in prefix.indices) {
      if (bytes[i] != prefix[i]) return false
    }
    return true
  }
}
