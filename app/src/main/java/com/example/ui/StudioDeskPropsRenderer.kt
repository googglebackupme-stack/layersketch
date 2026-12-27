package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.R
import com.example.model.StudioDeskStyle
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Photorealistic dual-target studio props renderer (Android Canvas MP4 + Compose DrawScope preview):
 *  - Upper-left: Real overhead studio photograph of a terracotta/stoneware ceramic water pot
 *    with recessed cavity water, pigment wisps, and subtle natural displacement ripples.
 *  - Lower-left: Real overhead studio photograph of a cream speckled porcelain ceramic palette
 *    with organic bristle-grooved paint mounds, feathered thin edges, subtle splatters & mixing smears.
 *  - Right side: Sculpted wooden/slate horizontal pen rest holding FULL-SCALE vertical real pens
 *    drawn directly via PenStylusRenderer (suppressFx = true).
 *  - Zero artificial UI/neon glow rings — strictly soft natural contact shadows & wet depth cues.
 */
object StudioDeskPropsRenderer {

  private const val PEN_LOGICAL_LEN = 82f
  private const val DAB_STAMP_SIZE = 128
  private const val SMEAR_STAMP_SIZE = 128

  // Exact normalized cavity geometry measured directly from img_ceramic_water_pot.png (400x400)
  private const val POT_BASIN_CX = 0.499f
  private const val POT_BASIN_CY = 0.499f
  private const val POT_BASIN_RADIUS = 0.349f

  // Deterministic delicate paint micro-splatter offsets around the mixing basin
  private val SPLATTER_DOTS = listOf(
    Triple(-0.34f, -0.26f, 0.032f),
    Triple(0.36f, -0.20f, 0.022f),
    Triple(-0.26f, 0.34f, 0.028f),
    Triple(0.29f, 0.35f, 0.034f),
    Triple(0.14f, -0.38f, 0.019f),
    Triple(-0.40f, 0.10f, 0.021f),
    Triple(0.41f, 0.12f, 0.018f)
  )

  private val assetsLock = Any()
  @Volatile private var paletteBitmap: Bitmap? = null
  @Volatile private var waterPotBitmap: Bitmap? = null
  @Volatile private var brushRestBitmap: Bitmap? = null
  @Volatile private var paletteImageBitmap: ImageBitmap? = null
  @Volatile private var waterPotImageBitmap: ImageBitmap? = null
  @Volatile private var brushRestImageBitmap: ImageBitmap? = null

  // Cached procedural height + alpha maps for bristle-grooved organic paint mounds & smears
  private val dabHeightFields = arrayOfNulls<Pair<FloatArray, FloatArray>>(3)
  private var smearHeightField: Pair<FloatArray, FloatArray>? = null
  private val dabBitmapCache = ConcurrentHashMap<Long, Bitmap>()
  private val dabImageCache = ConcurrentHashMap<Long, ImageBitmap>()
  private val smearBitmapCache = ConcurrentHashMap<Int, Bitmap>()
  private val smearImageCache = ConcurrentHashMap<Int, ImageBitmap>()

  private val filterPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
  private val multiplyPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
    xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
  }

  /** Lazily decodes & caches real studio photo drawables once for zero-jank preview & MP4 export. */
  fun ensureAssetsLoaded(context: Context) {
    if (paletteBitmap != null && waterPotBitmap != null && brushRestBitmap != null) return
    synchronized(assetsLock) {
      val opts = BitmapFactory.Options().apply { inScaled = false }
      if (paletteBitmap == null) {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_porcelain_palette, opts)?.let { bmp ->
          paletteBitmap = bmp
          paletteImageBitmap = bmp.asImageBitmap()
        }
      }
      if (waterPotBitmap == null) {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_ceramic_water_pot, opts)?.let { bmp ->
          waterPotBitmap = bmp
          waterPotImageBitmap = bmp.asImageBitmap()
        }
      }
      if (brushRestBitmap == null) {
        BitmapFactory.decodeResource(context.resources, R.drawable.img_wooden_brush_rest, opts)?.let { bmp ->
          brushRestBitmap = bmp
          brushRestImageBitmap = bmp.asImageBitmap()
        }
      }
      for (v in 0..2) {
        if (dabHeightFields[v] == null) dabHeightFields[v] = buildBristleDabField(v)
      }
      if (smearHeightField == null) smearHeightField = buildBrushSmearField()
    }
  }

  /** Generates a deterministic irregular organic paint mound with feathered edges & bristle grooves. */
  private fun buildBristleDabField(variant: Int): Pair<FloatArray, FloatArray> {
    val n = DAB_STAMP_SIZE
    val alphaOut = FloatArray(n * n)
    val shadeOut = FloatArray(n * n)
    val p1 = variant * 2.13f + 0.4f
    val p2 = variant * 1.37f + 1.1f
    val p3 = variant * 3.05f + 0.7f
    val grooveAngle = (variant - 1) * 0.24f
    val ca = cos(grooveAngle)
    val sa = sin(grooveAngle)

    for (y in 0 until n) {
      val ny = (y + 0.5f) / n * 2f - 1f
      for (x in 0 until n) {
        val nx = (x + 0.5f) / n * 2f - 1f
        // Rotate coordinates to carve natural diagonal bristle drag grooves
        val rx = nx * ca - ny * sa
        val ry = nx * sa + ny * ca
        val ang = atan2(ry, rx)
        // Elongated organic blob contour with multi-harmonic wavy boundary (never a clean oval!)
        val edgeR = 0.70f +
          0.11f * cos(ang * 2f + p1) +
          0.075f * sin(ang * 3f + p2) +
          0.045f * cos(ang * 5f - p3) +
          0.025f * sin(ang * 7f + p1 * 1.7f)
        // Slightly squashed perpendicular to stroke direction for authentic brush-deposit profile
        val dist = sqrt(rx * rx * 0.84f + ry * ry * 1.24f)
        val normDist = dist / edgeR.coerceAtLeast(0.42f)

        // Subtle wispy feathered tail along brushstroke ends
        val bristleWisp = (sin(ry * 26f + p2) * 0.045f + sin(ry * 47f - p1) * 0.025f) *
          (0.35f + 0.65f * kotlin.math.abs(rx))
        val effectiveDist = normDist + bristleWisp

        val a = when {
          effectiveDist <= 0.68f -> 1f
          effectiveDist >= 1.04f -> 0f
          else -> {
            val u = (effectiveDist - 0.68f) / 0.36f
            1f - u * u * (3f - 2f * u)
          }
        }
        // Carve parallel bristle grooves + subtle organic pigment grain
        val grooves = sin(ry * 24f + sin(rx * 5f + p1) * 1.15f) * 0.55f +
          sin(ry * 44f + p2) * 0.30f +
          cos(rx * 8f - ry * 6f + p3) * 0.15f
        val grain = hashNoise(x, y, variant) * 0.14f - 0.07f
        // Overhead top-left lighting slope: thicker mound top-left slightly brighter, lower-right deeper
        val domeSlope = (-nx * 0.24f - ny * 0.28f) * (1f - (normDist * 0.65f).coerceIn(0f, 1f))
        // Subtle bevel lip at paint edge for realistic thick impasto body
        val rimDark = if (effectiveDist in 0.62f..0.96f) -0.18f * ((effectiveDist - 0.62f) / 0.34f) else 0f
        val shade = (domeSlope + grooves * 0.22f + grain + rimDark).coerceIn(-0.55f, 0.45f)

        val idx = y * n + x
        alphaOut[idx] = a.coerceIn(0f, 1f)
        shadeOut[idx] = shade
      }
    }
    return alphaOut to shadeOut
  }

  /** Generates a thin feathered brushstroke smear stamp for progressive porcelain mixing stains. */
  private fun buildBrushSmearField(): Pair<FloatArray, FloatArray> {
    val n = SMEAR_STAMP_SIZE
    val alphaOut = FloatArray(n * n)
    val shadeOut = FloatArray(n * n)
    for (y in 0 until n) {
      val ny = (y + 0.5f) / n * 2f - 1f
      for (x in 0 until n) {
        val nx = (x + 0.5f) / n * 2f - 1f
        val curveY = ny - 0.16f * nx * nx
        val body = exp(-(nx * nx) / 0.58f) * exp(-(curveY * curveY) / 0.24f)
        val bristles = 0.62f + 0.38f * sin(curveY * 32f + nx * 2.5f) * 0.5f +
          0.22f * cos(curveY * 56f - nx * 1.4f)
        val grain = hashNoise(x, y, 7) * 0.12f
        val a = (body * bristles + grain * body).coerceIn(0f, 1f)
        // Thin watercolor/gouache edge pooling effect (slightly richer at outer fade)
        val pool = if (body in 0.15f..0.55f) -0.14f else 0.04f
        val idx = y * n + x
        alphaOut[idx] = a
        shadeOut[idx] = (pool + (bristles - 0.7f) * 0.18f).coerceIn(-0.35f, 0.25f)
      }
    }
    return alphaOut to shadeOut
  }

  private fun hashNoise(x: Int, y: Int, seed: Int): Float {
    var h = x * 374761393 + y * 668265263 + seed * 2147483647
    h = (h xor (h shr 13)) * 1274126177
    h = h xor (h shr 16)
    return ((h and 0x7FFF) / 32767f)
  }

  private fun getOrCreateDabBitmap(variant: Int, colorArgb: Int): Bitmap {
    val v = variant.coerceIn(0, 2)
    val key = (v.toLong() shl 32) or (colorArgb.toLong() and 0xFFFFFFFFL)
    dabBitmapCache[key]?.let { return it }

    val field = dabHeightFields[v] ?: buildBristleDabField(v).also { dabHeightFields[v] = it }
    val (alphaF, shadeF) = field
    val n = DAB_STAMP_SIZE
    val pixels = IntArray(n * n)
    val baseR = android.graphics.Color.red(colorArgb)
    val baseG = android.graphics.Color.green(colorArgb)
    val baseB = android.graphics.Color.blue(colorArgb)
    val isVeryLight = (0.299f * baseR + 0.587f * baseG + 0.114f * baseB) > 218f

    for (i in pixels.indices) {
      val a = alphaF[i]
      if (a <= 0.008f) {
        pixels[i] = 0
        continue
      }
      val s = shadeF[i]
      val r: Int
      val g: Int
      val b: Int
      if (s >= 0f) {
        // Subtle natural diffused satin crest highlight (never harsh flat white dot)
        val lift = s * (if (isVeryLight) 20f else 56f)
        r = (baseR + lift).toInt().coerceIn(0, 255)
        g = (baseG + lift).toInt().coerceIn(0, 255)
        b = (baseB + lift).toInt().coerceIn(0, 255)
      } else {
        // Rich darkened bristle groove / rim bevel
        val mul = (1f + s * 0.72f).coerceIn(0.45f, 1f)
        r = (baseR * mul).toInt().coerceIn(0, 255)
        g = (baseG * mul).toInt().coerceIn(0, 255)
        b = (baseB * mul).toInt().coerceIn(0, 255)
      }
      val ai = (a * 246f).toInt().coerceIn(0, 255)
      pixels[i] = (ai shl 24) or (r shl 16) or (g shl 8) or b
    }

    val bmp = Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    if (dabBitmapCache.size > 48) {
      dabBitmapCache.clear()
      dabImageCache.clear()
    }
    dabBitmapCache[key] = bmp
    return bmp
  }

  private fun getOrCreateDabImageBitmap(variant: Int, colorArgb: Int): ImageBitmap {
    val v = variant.coerceIn(0, 2)
    val key = (v.toLong() shl 32) or (colorArgb.toLong() and 0xFFFFFFFFL)
    dabImageCache[key]?.let { return it }
    val img = getOrCreateDabBitmap(v, colorArgb).asImageBitmap()
    dabImageCache[key] = img
    return img
  }

  private fun getOrCreateSmearBitmap(colorArgb: Int): Bitmap {
    smearBitmapCache[colorArgb]?.let { return it }
    val field = smearHeightField ?: buildBrushSmearField().also { smearHeightField = it }
    val (alphaF, shadeF) = field
    val n = SMEAR_STAMP_SIZE
    val pixels = IntArray(n * n)
    val baseR = android.graphics.Color.red(colorArgb)
    val baseG = android.graphics.Color.green(colorArgb)
    val baseB = android.graphics.Color.blue(colorArgb)

    for (i in pixels.indices) {
      val a = alphaF[i]
      if (a <= 0.01f) {
        pixels[i] = 0
        continue
      }
      val mul = (1f + shadeF[i] * 0.45f).coerceIn(0.65f, 1.12f)
      val r = (baseR * mul).toInt().coerceIn(0, 255)
      val g = (baseG * mul).toInt().coerceIn(0, 255)
      val b = (baseB * mul).toInt().coerceIn(0, 255)
      // Semi-translucent wash stain so porcelain glaze speckle remains subtly visible underneath
      val ai = (a * 118f).toInt().coerceIn(0, 255)
      pixels[i] = (ai shl 24) or (r shl 16) or (g shl 8) or b
    }
    val bmp = Bitmap.createBitmap(pixels, n, n, Bitmap.Config.ARGB_8888)
    if (smearBitmapCache.size > 24) {
      smearBitmapCache.clear()
      smearImageCache.clear()
    }
    smearBitmapCache[colorArgb] = bmp
    return bmp
  }

  private fun getOrCreateSmearImageBitmap(colorArgb: Int): ImageBitmap {
    smearImageCache[colorArgb]?.let { return it }
    val img = getOrCreateSmearBitmap(colorArgb).asImageBitmap()
    smearImageCache[colorArgb] = img
    return img
  }

  private fun darkenArgb(argb: Int, factor: Float): Int {
    val r = (android.graphics.Color.red(argb) * factor).toInt().coerceIn(0, 255)
    val g = (android.graphics.Color.green(argb) * factor).toInt().coerceIn(0, 255)
    val b = (android.graphics.Color.blue(argb) * factor).toInt().coerceIn(0, 255)
    return android.graphics.Color.rgb(r, g, b)
  }

  // =========================================================================
  // ANDROID CANVAS (MP4 EXPORT)
  // =========================================================================

  fun drawPropsToCanvas(
    canvas: Canvas,
    inventory: DeskPropInventory,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle,
    propState: DeskPropFrameState,
    alpha: Float = 1f,
    context: Context? = null
  ) {
    if (!inventory.hasAnyProps || alpha <= 0.02f) return
    if (context != null) ensureAssetsLoaded(context)
    val s = placement.paperToFrameScale
    val aInt = (alpha.coerceIn(0f, 1f) * 255f).toInt()
    val saveCount = canvas.saveLayerAlpha(null, aInt)
    try {
      if (inventory.usedColorsArgb.size >= 2) {
        val potX = placement.left + inventory.waterJarCenter.x * s
        val potY = placement.top + inventory.waterJarCenter.y * s
        val potR = inventory.waterJarRadius * s
        drawPhotoWaterPotToCanvas(canvas, potX, potY, potR, propState)

        val pRect = RectF(
          placement.left + inventory.paletteRect.left * s,
          placement.top + inventory.paletteRect.top * s,
          placement.left + inventory.paletteRect.right * s,
          placement.top + inventory.paletteRect.bottom * s
        )
        drawPhotoPorcelainPaletteToCanvas(canvas, pRect, inventory, placement, s, propState)
      }
      if (inventory.usedTools.size >= 2) {
        val tRect = RectF(
          placement.left + inventory.trayRect.left * s,
          placement.top + inventory.trayRect.top * s,
          placement.left + inventory.trayRect.right * s,
          placement.top + inventory.trayRect.bottom * s
        )
        drawVerticalBrushRackToCanvas(canvas, tRect, inventory, placement, deskStyle, s, propState)
      }
    } finally {
      canvas.restoreToCount(saveCount)
    }
  }

  private fun drawPhotoWaterPotToCanvas(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    r: Float,
    propState: DeskPropFrameState
  ) {
    // Grounded soft directional desk shadow (lower-right, matching studio overhead light)
    canvas.drawCircle(
      cx + r * 0.14f, cy + r * 0.18f, r * 1.12f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          cx + r * 0.12f, cy + r * 0.16f, r * 1.16f,
          intArrayOf(android.graphics.Color.argb(128, 10, 6, 4), android.graphics.Color.argb(56, 10, 6, 4), android.graphics.Color.TRANSPARENT),
          floatArrayOf(0.55f, 0.80f, 1f),
          Shader.TileMode.CLAMP
        )
      }
    )

    val potBmp = waterPotBitmap
    val dst = RectF(cx - r, cy - r, cx + r, cy + r)
    if (potBmp != null) {
      canvas.drawBitmap(potBmp, null, dst, filterPaint)
    }

    // Dynamic tinted water layered inside the exact measured hollow clay cavity
    val wCx = dst.left + dst.width() * POT_BASIN_CX
    val wCy = dst.top + dst.height() * POT_BASIN_CY
    val waterR = dst.width() * POT_BASIN_RADIUS
    val wt = propState.waterTintColorArgb
    val waterAlpha = (135 + propState.waterMurkiness * 72f).toInt().coerceIn(130, 212)

    canvas.drawCircle(
      wCx, wCy, waterR,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          wCx - waterR * 0.18f, wCy - waterR * 0.20f, waterR * 1.15f,
          intArrayOf(
            android.graphics.Color.argb(waterAlpha, (android.graphics.Color.red(wt) + 18).coerceAtMost(255), (android.graphics.Color.green(wt) + 18).coerceAtMost(255), (android.graphics.Color.blue(wt) + 18).coerceAtMost(255)),
            android.graphics.Color.argb(waterAlpha, android.graphics.Color.red(darkenArgb(wt, 0.56f)), android.graphics.Color.green(darkenArgb(wt, 0.56f)), android.graphics.Color.blue(darkenArgb(wt, 0.56f))),
            android.graphics.Color.argb((waterAlpha * 0.85f).toInt(), 18, 12, 8)
          ),
          floatArrayOf(0f, 0.68f, 1f),
          Shader.TileMode.CLAMP
        )
      }
    )

    // Subtle organic floating pigment wisps from previous brush rinses
    if (propState.mixedColorsHistory.isNotEmpty()) {
      propState.mixedColorsHistory.takeLast(3).forEachIndexed { idx, col ->
        val ang = idx * 2.1 + propState.waterRipple * 2.6
        val ox = cos(ang).toFloat() * waterR * 0.24f
        val oy = sin(ang).toFloat() * waterR * 0.22f
        val wRad = waterR * 0.44f
        canvas.drawCircle(
          wCx + ox, wCy + oy, wRad,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
              wCx + ox, wCy + oy, wRad,
              intArrayOf(
                android.graphics.Color.argb(46, android.graphics.Color.red(col), android.graphics.Color.green(col), android.graphics.Color.blue(col)),
                android.graphics.Color.TRANSPARENT
              ),
              null,
              Shader.TileMode.CLAMP
            )
          }
        )
      }
    }

    // Soft natural inner lip shadow anchoring the water surface deep inside the ceramic wall
    canvas.drawCircle(
      wCx, wCy, waterR,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          wCx + waterR * 0.14f, wCy + waterR * 0.16f, waterR * 1.02f,
          intArrayOf(android.graphics.Color.TRANSPARENT, android.graphics.Color.argb(128, 10, 6, 4)),
          floatArrayOf(0.58f, 1f),
          Shader.TileMode.CLAMP
        )
      }
    )

    // Subtle natural displacement ripple (soft dark wave + faint reflection — NO neon/white ring!)
    if (propState.waterRipple > 0.02f) {
      val f = propState.waterRipple
      val fade = (1f - f).coerceIn(0f, 1f)
      canvas.drawCircle(
        wCx, wCy, waterR * (0.16f + f * 0.72f),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (r * 0.052f).coerceAtLeast(1.1f)
          color = android.graphics.Color.argb((fade * 92f).toInt(), 12, 16, 20)
        }
      )
      canvas.drawArc(
        RectF(wCx - waterR * (0.15f + f * 0.68f), wCy - waterR * (0.15f + f * 0.68f), wCx + waterR * (0.15f + f * 0.68f), wCy + waterR * (0.15f + f * 0.68f)),
        198f, 76f, false,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeCap = Paint.Cap.ROUND
          strokeWidth = (r * 0.032f).coerceAtLeast(0.8f)
          color = android.graphics.Color.argb((fade * 74f).toInt(), 245, 240, 232)
        }
      )
    }

    // Whisper-soft daylight meniscus glint along top-left water surface edge
    canvas.drawArc(
      RectF(wCx - waterR * 0.88f, wCy - waterR * 0.88f, wCx + waterR * 0.88f, wCy + waterR * 0.88f),
      204f, 64f, false,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = (r * 0.040f).coerceAtLeast(0.8f)
        color = android.graphics.Color.argb(66, 250, 244, 235)
      }
    )
  }

  private fun drawPhotoPorcelainPaletteToCanvas(
    canvas: Canvas,
    rect: RectF,
    inventory: DeskPropInventory,
    placement: PaperPlacement,
    paperScale: Float,
    propState: DeskPropFrameState
  ) {
    // Soft grounded desk shadow underneath the real porcelain palette cutout
    canvas.drawOval(
      RectF(rect.left + rect.width() * 0.05f, rect.top + rect.height() * 0.04f, rect.right + rect.width() * 0.11f, rect.bottom + rect.height() * 0.05f),
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          rect.centerX() + rect.width() * 0.04f, rect.centerY() + rect.height() * 0.03f, rect.height() * 0.56f,
          intArrayOf(android.graphics.Color.argb(96, 12, 8, 6), android.graphics.Color.argb(38, 12, 8, 6), android.graphics.Color.TRANSPARENT),
          floatArrayOf(0.45f, 0.78f, 1f),
          Shader.TileMode.CLAMP
        )
      }
    )

    val palBmp = paletteBitmap
    if (palBmp != null) {
      canvas.drawBitmap(palBmp, null, rect, filterPaint)
    }

    // Progressive organic brush smears & delicate micro-splatters inside the recessed porcelain basin
    val mw = RectF(
      placement.left + inventory.mixingWellRect.left * paperScale,
      placement.top + inventory.mixingWellRect.top * paperScale,
      placement.left + inventory.mixingWellRect.right * paperScale,
      placement.top + inventory.mixingWellRect.bottom * paperScale
    )
    propState.mixedColorsHistory.forEachIndexed { idx, argb ->
      val smearBmp = getOrCreateSmearBitmap(argb)
      val ang = (idx * 47f) % 180f - 90f
      val ox = cos(idx * 1.9).toFloat() * mw.width() * 0.14f
      val oy = sin(idx * 1.9).toFloat() * mw.height() * 0.16f
      val halfW = mw.width() * (0.42f + (idx % 3) * 0.08f)
      val halfH = mw.height() * (0.28f + (idx % 2) * 0.06f)
      val dstSmear = RectF(mw.centerX() + ox - halfW, mw.centerY() + oy - halfH, mw.centerX() + ox + halfW, mw.centerY() + oy + halfH)
      canvas.save()
      canvas.rotate(ang, dstSmear.centerX(), dstSmear.centerY())
      canvas.drawBitmap(smearBmp, null, dstSmear, multiplyPaint)
      canvas.restore()

      val spl = SPLATTER_DOTS[idx % SPLATTER_DOTS.size]
      canvas.drawCircle(
        mw.centerX() + spl.first * mw.width() * 1.15f,
        mw.centerY() + spl.second * mw.height() * 1.05f,
        (mw.width() * spl.third).coerceAtLeast(1.0f),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = argb
          alpha = 132
        }
      )
    }

    // Organic bristle-grooved real paint mounds (ZERO ovals, ZERO neon/white glow rings!)
    val dabRadius = (rect.width() * 0.132f).coerceAtLeast(6.5f)
    val activeCluster = propState.activePaletteColorArgb?.let { inventory.matchClusterColor(it) }
    inventory.usedColorsArgb.forEachIndexed { idx, colorArgb ->
      val ptPaper = inventory.wellCenterForColor(colorArgb)
      val cx = placement.left + ptPaper.x * paperScale
      val cy = placement.top + ptPaper.y * paperScale
      val variant = idx % 3
      val rotDeg = (idx * 53f) % 180f - 90f
      val isDipping = (activeCluster == colorArgb) && propState.activePaletteRipple > 0.02f
      val dipDepth = if (isDipping) sin(propState.activePaletteRipple.coerceIn(0f, 1f) * PI).toFloat() else 0f

      val dabBmp = getOrCreateDabBitmap(variant, colorArgb)
      val half = dabRadius * 1.24f
      val dst = RectF(cx - half, cy - half, cx + half, cy + half)

      canvas.save()
      canvas.rotate(rotDeg, cx, cy)
      // 1. Soft directional ambient shadow directly under the sculpted paint mound
      canvas.drawCircle(
        cx + dabRadius * (0.14f + dipDepth * 0.04f),
        cy + dabRadius * (0.18f + dipDepth * 0.05f),
        dabRadius * (1.02f + dipDepth * 0.14f),
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = RadialGradient(
            cx + dabRadius * 0.12f, cy + dabRadius * 0.16f, dabRadius * (1.08f + dipDepth * 0.16f),
            intArrayOf(
              android.graphics.Color.argb((66 + dipDepth * 52f).toInt(), 22, 16, 12),
              android.graphics.Color.TRANSPARENT
            ),
            floatArrayOf(0.45f, 1f),
            Shader.TileMode.CLAMP
          )
        }
      )
      // 2. Subtle multiply feathered base bleed so real porcelain speckles whisper through thin edges
      canvas.drawBitmap(dabBmp, null, dst, multiplyPaint)
      // 3. Opaque bristle-grooved impasto body on top
      canvas.drawBitmap(dabBmp, null, dst, filterPaint)
      canvas.restore()

      // 4. Shadow-only wet brush contact depth when dipping (NO blue/white ring!)
      if (dipDepth > 0.04f) {
        canvas.drawCircle(
          cx + dabRadius * 0.06f,
          cy + dabRadius * 0.08f,
          dabRadius * 0.54f,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
              cx + dabRadius * 0.06f, cy + dabRadius * 0.08f, dabRadius * 0.54f,
              intArrayOf(android.graphics.Color.argb((dipDepth * 64f).toInt(), 12, 8, 6), android.graphics.Color.TRANSPARENT),
              null,
              Shader.TileMode.CLAMP
            )
          }
        )
      }
    }
  }

  private fun drawVerticalBrushRackToCanvas(
    canvas: Canvas,
    rect: RectF,
    inventory: DeskPropInventory,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle,
    paperScale: Float,
    propState: DeskPropFrameState
  ) {
    val isDark = deskStyle == StudioDeskStyle.DARK_STUDIO
    val rad = rect.width() * 0.08f

    val restBarTop = rect.top + rect.height() * 0.34f
    val restBarLeft = rect.left - rect.width() * 0.03f
    val restBarW = rect.width() * 1.06f
    val restBarH = (restBarW * (89f / 640f)).coerceAtLeast(16f)
    val restBar = RectF(restBarLeft, restBarTop, restBarLeft + restBarW, restBarTop + restBarH)
    // Soft grounded desk shadow beneath the real carved walnut bar
    canvas.drawRoundRect(
      RectF(restBar.left + 3f, restBar.top + 6f, restBar.right + 4f, restBar.bottom + 8f),
      rad * 0.45f, rad * 0.45f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(102, 8, 6, 4) }
    )
    val barBmp = brushRestBitmap
    if (barBmp != null) {
      canvas.drawBitmap(barBmp, null, restBar, filterPaint)
    } else {
      val barC1 = if (isDark) android.graphics.Color.rgb(66, 76, 92) else android.graphics.Color.rgb(174, 128, 84)
      val barC2 = if (isDark) android.graphics.Color.rgb(42, 49, 60) else android.graphics.Color.rgb(122, 82, 48)
      canvas.drawRoundRect(
        restBar, rad, rad,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(restBar.left, restBar.top, restBar.left, restBar.bottom, barC1, barC2, Shader.TileMode.CLAMP)
        }
      )
    }

    // Subtle secondary lower bar supporting the brush tails
    val tailBarTop = rect.top + rect.height() * 0.72f
    val tailBarH = restBarH * 0.62f
    val tailBar = RectF(rect.left - rect.width() * 0.01f, tailBarTop, rect.right + rect.width() * 0.01f, tailBarTop + tailBarH)
    canvas.drawRoundRect(
      RectF(tailBar.left + 2f, tailBar.top + 4f, tailBar.right + 3f, tailBar.bottom + 5f),
      rad * 0.4f, rad * 0.4f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(72, 8, 6, 4) }
    )
    if (barBmp != null) {
      canvas.drawBitmap(barBmp, null, tailBar, Paint(filterPaint).apply { alpha = 215 })
    }

    val targetPenLen = rect.height() * 0.78f
    val restingPenScale = (targetPenLen / PEN_LOGICAL_LEN).coerceIn(0.6f, 2.8f)

    inventory.usedTools.forEach { tool ->
      val tipPaper = inventory.slotCenterForTool(tool)
      val tipX = placement.left + tipPaper.x * paperScale
      val tipY = placement.top + tipPaper.y * paperScale
      val isActive = propState.activeTrayTool == tool
      val isEmpty = propState.emptyTrayTool == tool || (!propState.isTransitioning && propState.displayPenStyle == tool)

      val grooveW = (rect.width() / inventory.usedTools.size.coerceAtLeast(1) * 0.42f).coerceAtLeast(7f)
      val activeShadowBoost = if (isActive) (propState.activeTrayPulse * 48f).toInt() else 0
      canvas.drawRoundRect(
        RectF(tipX - grooveW / 2f, restBarTop + restBarH * 0.2f, tipX + grooveW / 2f, restBarTop + restBarH * 0.8f),
        grooveW * 0.35f, grooveW * 0.35f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = android.graphics.Color.argb((if (isEmpty) 155 else 95) + activeShadowBoost, 16, 12, 10)
        }
      )

      // Soft natural slot shadow on active pickup/return — NO glowing blue rectangle!
      if (isActive && propState.activeTrayPulse > 0.02f) {
        canvas.drawRoundRect(
          RectF(tipX - grooveW * 0.56f, tipY + 6f * restingPenScale, tipX + grooveW * 0.56f, tipY + targetPenLen),
          grooveW * 0.45f, grooveW * 0.45f,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb((propState.activeTrayPulse * 46f).toInt(), 12, 8, 6)
          }
        )
      }

      if (!isEmpty) {
        canvas.drawRoundRect(
          RectF(tipX - 3.6f * restingPenScale + 3.5f * restingPenScale, tipY + 6f * restingPenScale, tipX + 4.4f * restingPenScale + 3.5f * restingPenScale, tipY + targetPenLen + 3f * restingPenScale),
          4f * restingPenScale, 4f * restingPenScale,
          Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(62, 10, 10, 14) }
        )
        PenStylusRenderer.drawPenToCanvas(
          canvas = canvas,
          tipX = tipX,
          tipY = tipY,
          scale = restingPenScale,
          angleDegrees = 90f,
          penStyle = tool,
          isTouching = true,
          speedNorm = 0f,
          tiltOffsetDeg = 0f,
          suppressFx = true
        )
      }
    }
  }

  fun drawDipTipTintToCanvas(canvas: Canvas, tipX: Float, tipY: Float, colorArgb: Int, radius: Float) {
    canvas.drawCircle(
      tipX, tipY, radius * 1.45f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
          tipX, tipY, radius * 1.45f,
          intArrayOf(
            android.graphics.Color.argb(170, android.graphics.Color.red(colorArgb), android.graphics.Color.green(colorArgb), android.graphics.Color.blue(colorArgb)),
            android.graphics.Color.TRANSPARENT
          ),
          floatArrayOf(0f, 1f),
          Shader.TileMode.CLAMP
        )
      }
    )
  }

  // =========================================================================
  // COMPOSE DRAWSCOPE (LIVE PREVIEW)
  // =========================================================================

  fun drawPropsToDrawScope(
    drawScope: DrawScope,
    inventory: DeskPropInventory,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle,
    propState: DeskPropFrameState,
    alpha: Float = 1f,
    context: Context? = null
  ) {
    if (!inventory.hasAnyProps || alpha <= 0.02f) return
    if (context != null) ensureAssetsLoaded(context)
    val s = placement.paperToFrameScale
    val a = alpha.coerceIn(0f, 1f)

    if (inventory.usedColorsArgb.size >= 2) {
      val potX = placement.left + inventory.waterJarCenter.x * s
      val potY = placement.top + inventory.waterJarCenter.y * s
      val potR = inventory.waterJarRadius * s
      drawPhotoWaterPotToDrawScope(drawScope, potX, potY, potR, propState, a)

      val left = placement.left + inventory.paletteRect.left * s
      val top = placement.top + inventory.paletteRect.top * s
      val w = inventory.paletteRect.width * s
      val h = inventory.paletteRect.height * s
      drawPhotoPorcelainPaletteToDrawScope(drawScope, left, top, w, h, inventory, placement, s, propState, a)
    }
    if (inventory.usedTools.size >= 2) {
      val left = placement.left + inventory.trayRect.left * s
      val top = placement.top + inventory.trayRect.top * s
      val w = inventory.trayRect.width * s
      val h = inventory.trayRect.height * s
      drawVerticalBrushRackToDrawScope(drawScope, left, top, w, h, inventory, placement, deskStyle, s, propState, a)
    }
  }

  private fun drawPhotoWaterPotToDrawScope(
    ds: DrawScope,
    cx: Float,
    cy: Float,
    r: Float,
    propState: DeskPropFrameState,
    alpha: Float
  ) {
    ds.drawCircle(
      brush = Brush.radialGradient(
        colorStops = arrayOf(
          0.55f to Color(0xFF0A0604).copy(alpha = 0.48f * alpha),
          0.80f to Color(0xFF0A0604).copy(alpha = 0.22f * alpha),
          1f to Color.Transparent
        ),
        center = Offset(cx + r * 0.12f, cy + r * 0.16f),
        radius = r * 1.16f
      ),
      radius = r * 1.16f,
      center = Offset(cx + r * 0.12f, cy + r * 0.16f)
    )

    waterPotImageBitmap?.let { potImg ->
      ds.drawImage(
        image = potImg,
        dstOffset = IntOffset((cx - r).toInt(), (cy - r).toInt()),
        dstSize = IntSize((r * 2f).toInt().coerceAtLeast(1), (r * 2f).toInt().coerceAtLeast(1)),
        alpha = alpha
      )
    }

    val wCx = (cx - r) + r * 2f * POT_BASIN_CX
    val wCy = (cy - r) + r * 2f * POT_BASIN_CY
    val waterR = r * 2f * POT_BASIN_RADIUS
    val wt = propState.waterTintColorArgb
    val waterAlpha = ((0.52f + propState.waterMurkiness * 0.28f) * alpha).coerceIn(0f, 0.85f)

    ds.drawCircle(
      brush = Brush.radialGradient(
        colorStops = arrayOf(
          0f to Color(wt).copy(alpha = waterAlpha),
          0.68f to Color(darkenArgb(wt, 0.56f)).copy(alpha = waterAlpha),
          1f to Color(0xFF120C08).copy(alpha = waterAlpha * 0.85f)
        ),
        center = Offset(wCx - waterR * 0.18f, wCy - waterR * 0.20f),
        radius = waterR * 1.15f
      ),
      radius = waterR,
      center = Offset(wCx, wCy)
    )

    if (propState.mixedColorsHistory.isNotEmpty()) {
      propState.mixedColorsHistory.takeLast(3).forEachIndexed { idx, col ->
        val ang = idx * 2.1 + propState.waterRipple * 2.6
        val ox = cos(ang).toFloat() * waterR * 0.24f
        val oy = sin(ang).toFloat() * waterR * 0.22f
        val wRad = waterR * 0.44f
        ds.drawCircle(
          brush = Brush.radialGradient(
            listOf(Color(col).copy(alpha = 0.18f * alpha), Color.Transparent),
            center = Offset(wCx + ox, wCy + oy),
            radius = wRad
          ),
          radius = wRad,
          center = Offset(wCx + ox, wCy + oy)
        )
      }
    }

    // Soft natural inner rim shadow anchoring the water deep inside the real clay throat
    ds.drawCircle(
      brush = Brush.radialGradient(
        colorStops = arrayOf(0.58f to Color.Transparent, 1f to Color(0xFF0A0604).copy(alpha = 0.50f * alpha)),
        center = Offset(wCx + waterR * 0.14f, wCy + waterR * 0.16f),
        radius = waterR * 1.02f
      ),
      radius = waterR,
      center = Offset(wCx, wCy)
    )

    // Subtle natural displacement ripple (NO bright white/blue ring!)
    if (propState.waterRipple > 0.02f) {
      val f = propState.waterRipple
      val fade = (1f - f).coerceIn(0f, 1f)
      ds.drawCircle(
        color = Color(0xFF0C1014).copy(alpha = fade * 0.36f * alpha),
        radius = waterR * (0.16f + f * 0.72f),
        center = Offset(wCx, wCy),
        style = Stroke(width = (r * 0.052f).coerceAtLeast(1.0f))
      )
      ds.drawArc(
        color = Color(0xFFF5F0E8).copy(alpha = fade * 0.29f * alpha),
        startAngle = 198f,
        sweepAngle = 76f,
        useCenter = false,
        topLeft = Offset(wCx - waterR * (0.15f + f * 0.68f), wCy - waterR * (0.15f + f * 0.68f)),
        size = Size(waterR * (0.30f + f * 1.36f), waterR * (0.30f + f * 1.36f)),
        style = Stroke(width = (r * 0.032f).coerceAtLeast(0.8f))
      )
    }

    ds.drawArc(
      color = Color(0xFFFAF4EB).copy(alpha = 0.26f * alpha),
      startAngle = 204f,
      sweepAngle = 64f,
      useCenter = false,
      topLeft = Offset(wCx - waterR * 0.88f, wCy - waterR * 0.88f),
      size = Size(waterR * 1.76f, waterR * 1.76f),
      style = Stroke(width = (r * 0.040f).coerceAtLeast(0.8f))
    )
  }

  private fun drawPhotoPorcelainPaletteToDrawScope(
    ds: DrawScope,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    inventory: DeskPropInventory,
    placement: PaperPlacement,
    paperScale: Float,
    propState: DeskPropFrameState,
    alpha: Float
  ) {
    ds.drawOval(
      brush = Brush.radialGradient(
        colorStops = arrayOf(
          0.45f to Color(0xFF0C0806).copy(alpha = 0.36f * alpha),
          0.78f to Color(0xFF0C0806).copy(alpha = 0.14f * alpha),
          1f to Color.Transparent
        ),
        center = Offset(left + w * 0.54f, top + h * 0.53f),
        radius = h * 0.56f
      ),
      topLeft = Offset(left + w * 0.02f, top + h * 0.02f),
      size = Size(w * 1.08f, h * 1.04f)
    )

    paletteImageBitmap?.let { palImg ->
      ds.drawImage(
        image = palImg,
        dstOffset = IntOffset(left.toInt(), top.toInt()),
        dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
        alpha = alpha
      )
    }

    val mwL = placement.left + inventory.mixingWellRect.left * paperScale
    val mwT = placement.top + inventory.mixingWellRect.top * paperScale
    val mwW = inventory.mixingWellRect.width * paperScale
    val mwH = inventory.mixingWellRect.height * paperScale
    propState.mixedColorsHistory.forEachIndexed { idx, argb ->
      val smearImg = getOrCreateSmearImageBitmap(argb)
      val ang = (idx * 47f) % 180f - 90f
      val cx = mwL + mwW / 2f + cos(idx * 1.9).toFloat() * mwW * 0.14f
      val cy = mwT + mwH / 2f + sin(idx * 1.9).toFloat() * mwH * 0.16f
      val sw = mwW * (0.84f + (idx % 3) * 0.16f)
      val sh = mwH * (0.56f + (idx % 2) * 0.12f)
      ds.rotate(degrees = ang, pivot = Offset(cx, cy)) {
        drawImage(
          image = smearImg,
          dstOffset = IntOffset((cx - sw / 2f).toInt(), (cy - sh / 2f).toInt()),
          dstSize = IntSize(sw.toInt().coerceAtLeast(1), sh.toInt().coerceAtLeast(1)),
          alpha = alpha * 0.90f,
          blendMode = BlendMode.Multiply
        )
      }
      val spl = SPLATTER_DOTS[idx % SPLATTER_DOTS.size]
      ds.drawCircle(
        color = Color(argb).copy(alpha = 0.52f * alpha),
        radius = (mwW * spl.third).coerceAtLeast(1f),
        center = Offset(mwL + mwW / 2f + spl.first * mwW * 1.15f, mwT + mwH / 2f + spl.second * mwH * 1.05f)
      )
    }

    // Organic bristle-grooved real paint mounds (ZERO glowing blue/white rings!)
    val dabRadius = (w * 0.132f).coerceAtLeast(5.0f)
    val activeCluster = propState.activePaletteColorArgb?.let { inventory.matchClusterColor(it) }
    inventory.usedColorsArgb.forEachIndexed { idx, colorArgb ->
      val pt = inventory.wellCenterForColor(colorArgb)
      val cx = placement.left + pt.x * paperScale
      val cy = placement.top + pt.y * paperScale
      val variant = idx % 3
      val rotDeg = (idx * 53f) % 180f - 90f
      val isDipping = (activeCluster == colorArgb) && propState.activePaletteRipple > 0.02f
      val dipDepth = if (isDipping) sin(propState.activePaletteRipple.coerceIn(0f, 1f) * PI).toFloat() else 0f

      val dabImg = getOrCreateDabImageBitmap(variant, colorArgb)
      val half = dabRadius * 1.24f
      val sizePx = (half * 2f).toInt().coerceAtLeast(1)

      ds.rotate(degrees = rotDeg, pivot = Offset(cx, cy)) {
        drawCircle(
          brush = Brush.radialGradient(
            colorStops = arrayOf(
              0.45f to Color(0xFF16100C).copy(alpha = (0.26f + dipDepth * 0.20f) * alpha),
              1f to Color.Transparent
            ),
            center = Offset(cx + dabRadius * (0.12f + dipDepth * 0.04f), cy + dabRadius * (0.16f + dipDepth * 0.05f)),
            radius = dabRadius * (1.08f + dipDepth * 0.16f)
          ),
          radius = dabRadius * (1.08f + dipDepth * 0.16f),
          center = Offset(cx + dabRadius * (0.12f + dipDepth * 0.04f), cy + dabRadius * (0.16f + dipDepth * 0.05f))
        )
        drawImage(
          image = dabImg,
          dstOffset = IntOffset((cx - half).toInt(), (cy - half).toInt()),
          dstSize = IntSize(sizePx, sizePx),
          alpha = alpha * 0.90f,
          blendMode = BlendMode.Multiply
        )
        drawImage(
          image = dabImg,
          dstOffset = IntOffset((cx - half).toInt(), (cy - half).toInt()),
          dstSize = IntSize(sizePx, sizePx),
          alpha = alpha
        )
      }

      if (dipDepth > 0.04f) {
        ds.drawCircle(
          brush = Brush.radialGradient(
            listOf(Color(0xFF0C0806).copy(alpha = dipDepth * 0.25f * alpha), Color.Transparent),
            center = Offset(cx + dabRadius * 0.06f, cy + dabRadius * 0.08f),
            radius = dabRadius * 0.54f
          ),
          radius = dabRadius * 0.54f,
          center = Offset(cx + dabRadius * 0.06f, cy + dabRadius * 0.08f)
        )
      }
    }
  }

  private fun drawVerticalBrushRackToDrawScope(
    ds: DrawScope,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    inventory: DeskPropInventory,
    placement: PaperPlacement,
    deskStyle: StudioDeskStyle,
    paperScale: Float,
    propState: DeskPropFrameState,
    alpha: Float
  ) {
    val isDark = deskStyle == StudioDeskStyle.DARK_STUDIO
    val rad = CornerRadius(w * 0.08f, w * 0.08f)

    val restBarTop = top + h * 0.34f
    val restBarLeft = left - w * 0.03f
    val restBarW = w * 1.06f
    val restBarH = (restBarW * (89f / 640f)).coerceAtLeast(14f)
    ds.drawRoundRect(
      color = Color(0xFF080604).copy(alpha = 0.40f * alpha),
      topLeft = Offset(restBarLeft + 2.5f, restBarTop + 5f),
      size = Size(restBarW, restBarH),
      cornerRadius = CornerRadius(rad.x * 0.45f, rad.y * 0.45f)
    )
    val barImg = brushRestImageBitmap
    if (barImg != null) {
      ds.drawImage(
        image = barImg,
        dstOffset = IntOffset(restBarLeft.toInt(), restBarTop.toInt()),
        dstSize = IntSize(restBarW.toInt().coerceAtLeast(1), restBarH.toInt().coerceAtLeast(1)),
        alpha = alpha
      )
    } else {
      ds.drawRoundRect(
        brush = Brush.verticalGradient(
          colors = if (isDark) listOf(Color(0xFF424C5C).copy(alpha = alpha), Color(0xFF2A313C).copy(alpha = alpha))
          else listOf(Color(0xFFAE8054).copy(alpha = alpha), Color(0xFF7A5230).copy(alpha = alpha)),
          startY = restBarTop,
          endY = restBarTop + restBarH
        ),
        topLeft = Offset(restBarLeft, restBarTop),
        size = Size(restBarW, restBarH),
        cornerRadius = rad
      )
    }

    val tailBarTop = top + h * 0.72f
    val tailBarH = restBarH * 0.62f
    ds.drawRoundRect(
      color = Color(0xFF080604).copy(alpha = 0.28f * alpha),
      topLeft = Offset(left - w * 0.01f + 2f, tailBarTop + 3.5f),
      size = Size(w * 1.02f, tailBarH),
      cornerRadius = CornerRadius(rad.x * 0.4f, rad.y * 0.4f)
    )
    if (barImg != null) {
      ds.drawImage(
        image = barImg,
        dstOffset = IntOffset((left - w * 0.01f).toInt(), tailBarTop.toInt()),
        dstSize = IntSize((w * 1.02f).toInt().coerceAtLeast(1), tailBarH.toInt().coerceAtLeast(1)),
        alpha = alpha * 0.85f
      )
    }

    val targetPenLen = h * 0.78f
    val restingPenScale = (targetPenLen / PEN_LOGICAL_LEN).coerceIn(0.6f, 2.8f)

    inventory.usedTools.forEach { tool ->
      val tipPaper = inventory.slotCenterForTool(tool)
      val tipX = placement.left + tipPaper.x * paperScale
      val tipY = placement.top + tipPaper.y * paperScale
      val isActive = propState.activeTrayTool == tool
      val isEmpty = propState.emptyTrayTool == tool || (!propState.isTransitioning && propState.displayPenStyle == tool)

      val grooveW = (w / inventory.usedTools.size.coerceAtLeast(1) * 0.42f).coerceAtLeast(5f)
      val activeShadowBoost = if (isActive) propState.activeTrayPulse * 0.18f else 0f
      ds.drawRoundRect(
        color = Color(0xFF100C0A).copy(alpha = ((if (isEmpty) 0.62f else 0.36f) + activeShadowBoost).coerceAtMost(0.88f) * alpha),
        topLeft = Offset(tipX - grooveW / 2f, restBarTop + restBarH * 0.2f),
        size = Size(grooveW, restBarH * 0.6f),
        cornerRadius = CornerRadius(grooveW * 0.35f, grooveW * 0.35f)
      )

      // Soft natural slot shadow on active pickup/return — NO glowing blue rectangle!
      if (isActive && propState.activeTrayPulse > 0.02f) {
        ds.drawRoundRect(
          color = Color(0xFF0C0806).copy(alpha = propState.activeTrayPulse * 0.18f * alpha),
          topLeft = Offset(tipX - grooveW * 0.56f, tipY + 6f * restingPenScale),
          size = Size(grooveW * 1.12f, targetPenLen - 6f * restingPenScale),
          cornerRadius = CornerRadius(grooveW * 0.45f, grooveW * 0.45f)
        )
      }

      if (!isEmpty) {
        ds.drawRoundRect(
          color = Color(0xFF0A0A0E).copy(alpha = 0.24f * alpha),
          topLeft = Offset(tipX - 3.6f * restingPenScale + 3f * restingPenScale, tipY + 6f * restingPenScale),
          size = Size(8f * restingPenScale, targetPenLen - 3f * restingPenScale),
          cornerRadius = CornerRadius(4f * restingPenScale, 4f * restingPenScale)
        )
        PenStylusRenderer.drawPenToDrawScope(
          drawScope = ds,
          tipX = tipX,
          tipY = tipY,
          scale = restingPenScale,
          angleDegrees = 90f,
          penStyle = tool,
          isTouching = true,
          speedNorm = 0f,
          tiltOffsetDeg = 0f,
          suppressFx = true
        )
      }
    }
  }

  fun drawDipTipTintToDrawScope(ds: DrawScope, tipX: Float, tipY: Float, colorArgb: Int, radius: Float) {
    ds.drawCircle(
      brush = Brush.radialGradient(
        colors = listOf(Color(colorArgb).copy(alpha = 0.66f), Color.Transparent),
        center = Offset(tipX, tipY),
        radius = radius * 1.45f
      ),
      radius = radius * 1.45f,
      center = Offset(tipX, tipY)
    )
  }
}
