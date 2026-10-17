package com.lyy.keepassa.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.provider.Settings
import android.util.AttributeSet
import android.view.Choreographer
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 动态毛玻璃背景：多个大半径径向渐变色斑沿各自的利萨茹轨迹缓慢漂移，
 * 自然混色出流动的色彩场，顶部盖一层半透明白 scrim 保持雾面质感与文字可读性。
 * 系统关闭动画时长时退化为静态色斑。
 */
class GlassBackgroundView @JvmOverloads constructor(
  context: Context,
  attrs: AttributeSet? = null,
  defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

  private class Blob(
    val baseX: Float,
    val baseY: Float,
    val radius: Float,
    val ampX: Float,
    val ampY: Float,
    val speedX: Float,
    val speedY: Float,
    val phaseX: Float,
    val phaseY: Float,
    shader: RadialGradient
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
  }

  private val scrimPaint = Paint().apply { color = DEFAULT_SCRIM_COLOR }
  private val topWashPaint = Paint()
  private var topWashHeight = 0
  private var colors: List<Int> = emptyList()
  private var blobs: List<Blob> = emptyList()
  private var running = false
  private var startUptimeMs = 0L
  private var elapsedBase = 0f

  private val frameCallback = object : Choreographer.FrameCallback {
    private var lastFrameMs = 0L

    override fun doFrame(frameMs: Long) {
      if (!running) {
        return
      }
      // 色斑漂移很慢，30fps 足够，省电
      if (frameMs - lastFrameMs >= FRAME_INTERVAL_MS) {
        lastFrameMs = frameMs
        invalidate()
      }
      Choreographer.getInstance().postFrameCallback(this)
    }
  }

  /**
   * 色斑之上的白 scrim。默认 35% 白（详情页配方）。
   * 场太淡时卡片透不出明度差，主页用更低的值让色斑真正显色。
   */
  fun setScrimColor(color: Int) {
    scrimPaint.color = color
    invalidate()
  }

  /**
   * 顶部洗白带（状态栏高度）：头部 AppBarLayout 从状态栏下沿才开始，
   * 状态栏那段露出的是未洗色的原场，和头部玻璃带接不上。
   * 画一条与头部同色的洗白，让状态栏和头部连成一条（同色硬边界肉眼无缝）。
   */
  fun setTopWash(heightPx: Int, color: Int) {
    topWashHeight = heightPx
    topWashPaint.color = color
    invalidate()
  }

  /**
   * @param colors 色斑颜色，建议传 3-4 个
   */
  fun setColors(colors: List<Int>) {
    if (colors.isEmpty() || colors == this.colors) {
      return
    }
    this.colors = colors
    buildBlobs()
    if (isAttachedToWindow && windowVisibility == VISIBLE) {
      start()
    }
    invalidate()
  }

  override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
    super.onSizeChanged(w, h, oldw, oldh)
    buildBlobs()
  }

  override fun onDraw(canvas: Canvas) {
    super.onDraw(canvas)
    if (blobs.isEmpty()) {
      return
    }
    val t = elapsedBase + if (running) {
      (SystemClock.uptimeMillis() - startUptimeMs) / 1000f
    } else {
      0f
    }
    for (blob in blobs) {
      val cx = blob.baseX + blob.ampX * sin(t * blob.speedX + blob.phaseX)
      val cy = blob.baseY + blob.ampY * cos(t * blob.speedY + blob.phaseY)
      canvas.save()
      canvas.translate(cx, cy)
      canvas.drawCircle(0f, 0f, blob.radius, blob.paint)
      canvas.restore()
    }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)
    if (topWashHeight > 0) {
      canvas.drawRect(0f, 0f, width.toFloat(), topWashHeight.toFloat(), topWashPaint)
    }
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    start()
  }

  override fun onDetachedFromWindow() {
    stop()
    super.onDetachedFromWindow()
  }

  override fun onVisibilityChanged(changedView: View, visibility: Int) {
    super.onVisibilityChanged(changedView, visibility)
    if (visibility == VISIBLE) {
      start()
    } else {
      stop()
    }
  }

  private fun buildBlobs() {
    if (colors.isEmpty() || width == 0 || height == 0) {
      blobs = emptyList()
      return
    }
    val radius = maxOf(width, height) * 0.42f
    blobs = colors.take(ANCHORS.size).mapIndexed { i, color ->
      val speed = (2.0 * PI / PERIODS[i % PERIODS.size]).toFloat()
      val phase = i * 2.1f
      Blob(
        baseX = width * ANCHORS[i].first,
        baseY = height * ANCHORS[i].second,
        radius = radius,
        ampX = width * 0.32f,
        ampY = height * 0.30f,
        speedX = speed,
        speedY = speed * 0.83f,
        phaseX = phase,
        phaseY = phase * 1.7f,
        shader = RadialGradient(
          0f, 0f, radius,
          intArrayOf(
            ColorUtils.setAlphaComponent(color, 255),
            ColorUtils.setAlphaComponent(color, 110),
            ColorUtils.setAlphaComponent(color, 0)
          ),
          floatArrayOf(0f, 0.5f, 1f),
          Shader.TileMode.CLAMP
        )
      )
    }
  }

  private fun start() {
    if (running || blobs.isEmpty() || isRemoveAnimationsEnabled()) {
      return
    }
    running = true
    startUptimeMs = SystemClock.uptimeMillis()
    Choreographer.getInstance().postFrameCallback(frameCallback)
  }

  private fun stop() {
    if (!running) {
      return
    }
    running = false
    Choreographer.getInstance().removeFrameCallback(frameCallback)
    elapsedBase += (SystemClock.uptimeMillis() - startUptimeMs) / 1000f
  }

  private fun isRemoveAnimationsEnabled(): Boolean {
    return Settings.Global.getFloat(
      context.contentResolver,
      Settings.Global.ANIMATOR_DURATION_SCALE, 1f
    ) == 0f
  }

  companion object {
    private const val FRAME_INTERVAL_MS = 33L
    private val DEFAULT_SCRIM_COLOR = 0x59FFFFFF.toInt()
    private val ANCHORS = arrayOf(
      0.20f to 0.22f,
      0.80f to 0.26f,
      0.24f to 0.80f,
      0.78f to 0.76f
    )
    private val PERIODS = floatArrayOf(12f, 16f, 9f, 14f)
  }
}
