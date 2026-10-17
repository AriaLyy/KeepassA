package com.lyy.keepassa.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.LinearGradient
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
  private var blobPeriodScale = 1f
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
   * 顶部洗白带（状态栏 + 库名行 + tab 行整段）：head_bar 与 TabLayout 自身透明，
   * 三段透出的都是这同一块洗白带——色值一致、列表滚动时库名行滑出露出的也是它。
   * [fadePx] 为底部渐隐长度：洗白带下缘渐隐进色斑场，避免与卡片区形成硬色阶。
   */
  fun setTopWash(heightPx: Int, color: Int, fadePx: Int = 0) {
    topWashHeight = heightPx
    if (fadePx > 0 && heightPx > fadePx) {
      topWashPaint.shader = LinearGradient(
        0f, (heightPx - fadePx).toFloat(), 0f, heightPx.toFloat(),
        color, 0x00000000, Shader.TileMode.CLAMP
      )
    } else {
      topWashPaint.shader = null
      topWashPaint.color = color
    }
    invalidate()
  }

  /**
   * 色斑漂移速度倍率：>1 更快。默认 1（详情页节奏）；
   * 首页场大部分被卡片盖住，可见区域小，需要更快的漂移才读得出"在动"。
   */
  fun setBlobPeriodScale(scale: Float) {
    if (scale == blobPeriodScale) {
      return
    }
    blobPeriodScale = scale
    buildBlobs()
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
    // 布局完成后色斑才可用，此时补一次启动：兜住首次启动的可见性/时序竞态
    start()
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
      val speed = (2.0 * PI / PERIODS[i % PERIODS.size] * blobPeriodScale).toFloat()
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
    // 不检查 blobs 是否为空：首次启动时 onVisibilityChanged(false→true) 的时序
    // 早于 onSizeChanged，这里若被空 blobs 拦下，动画循环会死掉且不再有人
    // 重新拉起（表现就是"只有第一次启动光斑不动"）。空转的 invalidate 无害。
    if (running || isRemoveAnimationsEnabled()) {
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
