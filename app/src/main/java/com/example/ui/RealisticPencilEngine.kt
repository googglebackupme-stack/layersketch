package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import com.example.model.DrawingToolType
import com.example.model.PaperTextureType
import com.example.model.PencilGrade
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Unified Realistic Pencil & Dry-Media Rendering Engine.
 *
 * Key realism pillars shared identically across Live Canvas, Cached Layers,
 * Brush Library Preview, and Reels MP4 Export:
 * 1. Seamless tileable 256×256 procedural paper-tooth heightmap shaders auto-matched
 *    to the layer's PaperTextureType (SMOOTH, COLD_PRESS, ROUGH_CHARCOAL, VINTAGE_KRAFT, CANVAS_GRAIN).
 * 2. Pressure + finger-velocity-driven variable-width ribbon geometry with natural
 *    entry/exit tapering so strokes flick sharply instead of ending in blunt tubes.
 * 3. Multi-pass graphite shading build-up: open tooth halo, primary textured body,
 *    and denser high-pressure core so repeated passes smoothly darken paper valleys.
 * 4. Broad angled dab stamping for flat shading pencils, graphite sticks, charcoal sticks,
 *    sanguine crayons, colored pencils, and creamy conté.
 * 5. Multi-fiber parallel dry-graphite strokes for the cross-hatching pencil.
 */
object RealisticPencilEngine {

  private const val TOOTH_SIZE = 256
  private data class ToothBitmapPair(
    val openBmp: Bitmap,
    val richBmp: Bitmap
  )
  private data class ToothShaderPair(
    val openShader: BitmapShader, // Crisp raised peaks — reveals paper grain valleys on light passes
    val richShader: BitmapShader  // Fuller tooth fill — builds darker shading under heavy pressure
  )

  private val toothBitmapCache = HashMap<PaperTextureType, ToothBitmapPair>()
  private val threadLocalShaders = ThreadLocal.withInitial { HashMap<PaperTextureType, ToothShaderPair>() }
  private val threadLocalMatrix = ThreadLocal.withInitial { Matrix() }

  /**
   * Simulates natural artist finger pressure from stroke speed:
   * - Slow deliberate shading (< 120 px/s) -> richer, heavier pressure (0.68..0.88)
   * - Fast sketching flicks (> 1050 px/s) -> lighter, sharper pressure (0.20..0.38)
   */
  fun estimateFingerPressure(
    distPx: Float,
    dtMs: Long,
    prevPressure: Float,
    velocitySensitivity: Float = 0.65f
  ): Float {
    val safeDt = dtMs.coerceIn(4L, 120L).toFloat()
    val speedPxPerSec = (distPx / safeDt) * 1000f
    // Normalize speed across natural mobile sketching speeds (120..1200 px/s)
    val t = ((speedPxPerSec - 110f) / 1080f).coerceIn(0f, 1f)
    val rawPressure = 0.88f - t * 0.66f // slow = 0.88, fast = 0.22
    val blended = 0.56f + (rawPressure - 0.56f) * velocitySensitivity.coerceIn(0f, 1f)
    return (prevPressure * 0.58f + blended * 0.42f).coerceIn(0.16f, 0.96f)
  }

  private fun getToothBitmaps(texture: PaperTextureType): ToothBitmapPair {
    synchronized(toothBitmapCache) {
      toothBitmapCache[texture]?.let { return it }
      val pair = ToothBitmapPair(
        openBmp = buildToothBitmap(texture, fillBias = 0.0f),
        richBmp = buildToothBitmap(texture, fillBias = 0.34f)
      )
      toothBitmapCache[texture] = pair
      return pair
    }
  }

  private fun getToothShaders(texture: PaperTextureType): ToothShaderPair {
    val localMap = threadLocalShaders.get() ?: HashMap<PaperTextureType, ToothShaderPair>().also {
      threadLocalShaders.set(it)
    }
    localMap[texture]?.let { return it }
    val bmps = getToothBitmaps(texture)
    val pair = ToothShaderPair(
      openShader = BitmapShader(bmps.openBmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT),
      richShader = BitmapShader(bmps.richBmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    )
    localMap[texture] = pair
    return pair
  }

  /**
   * Synthesizes a seamless periodic tileable paper-tooth bitmap (ARGB_8888 white + tooth alpha).
   * Using white RGB + tooth alpha paired with PorterDuffColorFilter(opaqueRgb, SRC_IN) ensures
   * identical crisp rendering on every hardware/software Android Canvas.
   */
  private fun buildToothBitmap(texture: PaperTextureType, fillBias: Float): Bitmap {
    val bmp = Bitmap.createBitmap(TOOTH_SIZE, TOOTH_SIZE, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(TOOTH_SIZE * TOOTH_SIZE)
    val size = TOOTH_SIZE

    for (y in 0 until size) {
      for (x in 0 until size) {
        val h = samplePeriodicPaperHeight(x, y, size, texture)
        val aFloat = when (texture) {
          PaperTextureType.SMOOTH -> {
            // Silky hot-press paper with delicate micro-grain
            (0.76f + h * 0.24f + fillBias * 0.16f).coerceIn(0.65f, 1.0f)
          }
          PaperTextureType.COLD_PRESS -> {
            // Classic rounded watercolor tooth bumps and crisp valleys
            val shaped = ((h - 0.18f) / 0.82f).coerceIn(0f, 1f)
            (0.14f + shaped * 0.86f + fillBias * (1f - shaped) * 0.72f).coerceIn(0.06f, 1.0f)
          }
          PaperTextureType.ROUGH_CHARCOAL -> {
            // Bold laid charcoal ridges with deep untouched grain pockets
            val shaped = ((h - 0.26f) / 0.74f).coerceIn(0f, 1f)
            (0.08f + shaped * 0.92f + fillBias * (1f - shaped) * 0.65f).coerceIn(0.04f, 1.0f)
          }
          PaperTextureType.VINTAGE_KRAFT -> {
            // Organic directional fiber sheen with medium tooth
            val shaped = ((h - 0.14f) / 0.86f).coerceIn(0f, 1f)
            (0.24f + shaped * 0.76f + fillBias * (1f - shaped) * 0.62f).coerceIn(0.12f, 1.0f)
          }
          PaperTextureType.CANVAS_GRAIN -> {
            // Crisp woven linen cross-hatch peaks catching graphite
            val shaped = ((h - 0.20f) / 0.80f).coerceIn(0f, 1f)
            (0.10f + shaped * 0.90f + fillBias * (1f - shaped) * 0.66f).coerceIn(0.05f, 1.0f)
          }
          PaperTextureType.TONED_TAN, PaperTextureType.TONED_GRAY -> {
            val shaped = ((h - 0.16f) / 0.84f).coerceIn(0f, 1f)
            (0.18f + shaped * 0.82f + fillBias * (1f - shaped) * 0.68f).coerceIn(0.08f, 1.0f)
          }
          PaperTextureType.DECKLE_COTTON -> {
            val shaped = ((h - 0.24f) / 0.76f).coerceIn(0f, 1f)
            (0.10f + shaped * 0.90f + fillBias * (1f - shaped) * 0.68f).coerceIn(0.05f, 1.0f)
          }
          PaperTextureType.DOT_GRID, PaperTextureType.ISOMETRIC_GRID -> {
            (0.72f + h * 0.28f + fillBias * 0.18f).coerceIn(0.60f, 1.0f)
          }
        }
        val alphaByte = (aFloat * 255f).toInt().coerceIn(0, 255)
        pixels[y * size + x] = (alphaByte shl 24) or 0x00FFFFFF
      }
    }
    bmp.setPixels(pixels, 0, size, 0, 0, size, size)
    return bmp
  }

  /** Seamless periodic value-noise + paper structure in 0..1 */
  private fun samplePeriodicPaperHeight(
    x: Int,
    y: Int,
    period: Int,
    texture: PaperTextureType
  ): Float {
    val nFine = periodicValueNoise(x, y, period, cellSize = 4, seed = 101)
    val nMed = periodicValueNoise(x, y, period, cellSize = 8, seed = 211)
    val nCoarse = periodicValueNoise(x, y, period, cellSize = 16, seed = 307)
    val base = nFine * 0.44f + nMed * 0.36f + nCoarse * 0.20f

    return when (texture) {
      PaperTextureType.SMOOTH -> 0.55f + base * 0.45f
      PaperTextureType.COLD_PRESS -> {
        val dimple = periodicValueNoise(x, y, period, cellSize = 6, seed = 433)
        (base * 0.62f + dimple * 0.38f).coerceIn(0f, 1f)
      }
      PaperTextureType.ROUGH_CHARCOAL -> {
        // Horizontal laid-paper ribs + strong fine grain
        val rib = 0.5f + 0.5f * sin((y.toFloat() / period.toFloat()) * 2.0 * PI * 32.0).toFloat()
        val fineChip = periodicValueNoise(x, y, period, cellSize = 3, seed = 557)
        (rib * 0.34f + fineChip * 0.40f + base * 0.26f).coerceIn(0f, 1f)
      }
      PaperTextureType.VINTAGE_KRAFT -> {
        val fiber = periodicValueNoise((x + y / 2) % period, y, period, cellSize = 12, seed = 677)
        (base * 0.64f + fiber * 0.36f).coerceIn(0f, 1f)
      }
      PaperTextureType.CANVAS_GRAIN -> {
        val u = (x.toFloat() / period.toFloat()) * 2.0 * PI * 24.0
        val v = (y.toFloat() / period.toFloat()) * 2.0 * PI * 24.0
        val warp = (0.5f + 0.5f * cos(u).toFloat())
        val weft = (0.5f + 0.5f * cos(v).toFloat())
        val weave = max(warp, weft) * 0.68f + min(warp, weft) * 0.32f
        (weave * 0.60f + base * 0.40f).coerceIn(0f, 1f)
      }
      PaperTextureType.TONED_TAN, PaperTextureType.TONED_GRAY -> {
        val tooth = periodicValueNoise(x, y, period, cellSize = 5, seed = 719)
        (base * 0.58f + tooth * 0.42f).coerceIn(0f, 1f)
      }
      PaperTextureType.DECKLE_COTTON -> {
        val rag = periodicValueNoise(x, y, period, cellSize = 7, seed = 823)
        val dimple = periodicValueNoise((x + 3) % period, (y + 5) % period, period, cellSize = 4, seed = 911)
        (rag * 0.46f + dimple * 0.34f + base * 0.20f).coerceIn(0f, 1f)
      }
      PaperTextureType.DOT_GRID, PaperTextureType.ISOMETRIC_GRID -> 0.58f + base * 0.42f
    }
  }

  private fun periodicValueNoise(
    x: Int,
    y: Int,
    period: Int,
    cellSize: Int,
    seed: Int
  ): Float {
    val cells = (period / cellSize).coerceAtLeast(1)
    val fx = (x.toFloat() / cellSize)
    val fy = (y.toFloat() / cellSize)
    val x0 = fx.toInt().mod(cells)
    val y0 = fy.toInt().mod(cells)
    val x1 = (x0 + 1).mod(cells)
    val y1 = (y0 + 1).mod(cells)
    val tx = smoothstep01(fx - fx.toInt())
    val ty = smoothstep01(fy - fy.toInt())

    val v00 = hash01(x0, y0, seed)
    val v10 = hash01(x1, y0, seed)
    val v01 = hash01(x0, y1, seed)
    val v11 = hash01(x1, y1, seed)
    val a = v00 + (v10 - v00) * tx
    val b = v01 + (v11 - v01) * tx
    return a + (b - a) * ty
  }

  private fun hash01(x: Int, y: Int, seed: Int): Float {
    var h = x * 374761393 + y * 668265263 + seed * 1442695041
    h = (h xor (h shr 13)) * 1274126177
    h = h xor (h shr 16)
    return (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
  }

  private fun smoothstep01(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
  }

  private data class SamplePt(
    val x: Float,
    val y: Float,
    val pressure: Float,
    val nx: Float,
    val ny: Float,
    val dist: Float
  )

  /**
   * Draws a single stroke onto an Android Canvas with full realistic pencil physics,
   * auto-matched paper-tooth texture, variable-width tapering, and optional PorterDuff blend mode.
   */
  fun drawStroke(
    canvas: Canvas,
    stroke: PencilStroke,
    scale: Float = 1.0f,
    layerAlpha: Float = 1.0f,
    paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
    xfermode: PorterDuffXfermode? = null,
    eraseAsClear: Boolean = false,
    eraserColor: Int = AndroidColor.WHITE,
    fillReveal: Float = 1.0f
  ) {
    // Timestamped fill operations (flood / lasso / gradient)
    if (stroke.isFillOperation) {
      FillToolEngine.drawFillOperation(
        canvas = canvas,
        stroke = stroke,
        scale = scale,
        layerAlpha = layerAlpha,
        revealProgress = fillReveal,
        xfermode = xfermode
      )
      return
    }

    val rawPts = stroke.points
    if (rawPts.isEmpty()) return

    val snap = stroke.brushSnapshot
    val effectiveFlow = (snap?.flow ?: 1.0f).coerceIn(0.05f, 1.0f)
    val effectiveAlpha = (stroke.opacity * effectiveFlow * layerAlpha).coerceIn(0f, 1f)
    if (effectiveAlpha <= 0.004f) return

    // Apply 3-point pressure curve from snapshot (never affects old strokes without snapshot)
    val pts = if (snap != null && (snap.pressureToSize || snap.pressureToOpacity)) {
      rawPts.map { pt ->
        val mapped = snap.evalPressure(pt.pressure)
        pt.copy(pressure = if (snap.pressureToSize) mapped else 0.65f)
      }
    } else {
      rawPts
    }

    val rawGrade = PencilPalette.getGrade(stroke.pencilGrade)
    val grade = if (snap != null) {
      rawGrade.copy(
        toolType = snap.baseToolType,
        taperStart = snap.taperStart.coerceIn(0f, 0.44f),
        taperEnd = snap.taperEnd.coerceIn(0f, 0.44f),
        toothSensitivity = snap.toothSensitivity.coerceIn(0f, 1f),
        buildupRate = snap.buildupRate.coerceIn(0.15f, 1f),
        velocitySensitivity = snap.velocitySensitivity.coerceIn(0f, 1f)
      )
    } else if (
      stroke.taperStartOverride != null ||
      stroke.taperEndOverride != null ||
      stroke.toothOverride != null ||
      stroke.buildupOverride != null
    ) {
      rawGrade.copy(
        taperStart = (stroke.taperStartOverride ?: rawGrade.taperStart).coerceIn(0f, 0.44f),
        taperEnd = (stroke.taperEndOverride ?: rawGrade.taperEnd).coerceIn(0f, 0.44f),
        toothSensitivity = (stroke.toothOverride ?: rawGrade.toothSensitivity).coerceIn(0f, 1f),
        buildupRate = (stroke.buildupOverride ?: rawGrade.buildupRate).coerceIn(0.15f, 1f)
      )
    } else {
      rawGrade
    }
    val rawArgb = if (stroke.isEraser) eraserColor else stroke.color.toArgb()
    val opaqueRgb = rawArgb or 0xFF000000.toInt()
    val baseWidth = (stroke.width * scale).coerceAtLeast(0.7f)

    if (stroke.isEraser) {
      drawEraserStroke(canvas, pts, scale, baseWidth, effectiveAlpha, xfermode, eraseAsClear, eraserColor)
      return
    }

    if (pts.size == 1) {
      drawSingleTapDot(canvas, pts[0], scale, baseWidth, effectiveAlpha, opaqueRgb, grade, paperTexture, xfermode)
      return
    }

    // Calligraphy flat-nib qalam mode (when snapshot specifies nibWidthRatio < 0.88)
    if (snap != null && snap.usesCalligraphyNib) {
      drawCalligraphyNibRibbon(
        canvas = canvas,
        rawPts = pts,
        scale = scale,
        baseWidth = baseWidth,
        alpha = effectiveAlpha,
        opaqueRgb = opaqueRgb,
        nibAngleDeg = snap.nibAngleDeg,
        nibWidthRatio = snap.nibWidthRatio,
        toothSensitivity = grade.toothSensitivity,
        paperTexture = paperTexture,
        pressureToOpacity = snap.pressureToOpacity,
        scatter = snap.scatter,
        spacing = snap.spacing,
        xfermode = xfermode
      )
      return
    }

    // Optional scatter stamp pass for custom brushes with scatter > 0.05
    if (snap != null && snap.scatter > 0.05f) {
      drawScatteredCustomDabs(
        canvas = canvas,
        rawPts = pts,
        scale = scale,
        baseWidth = baseWidth,
        alpha = effectiveAlpha,
        opaqueRgb = opaqueRgb,
        scatter = snap.scatter,
        spacing = snap.spacing,
        rotationDeg = snap.rotationDeg,
        pressureToOpacity = snap.pressureToOpacity,
        strokeSeed = stroke.id.hashCode(),
        xfermode = xfermode
      )
      return
    }

    when (grade.toolType) {
      DrawingToolType.PENCIL,
      DrawingToolType.MECH_PENCIL -> {
        drawTaperedGraphitePencil(
          canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, paperTexture, xfermode
        )
      }
      DrawingToolType.GRAPHITE_STICK,
      DrawingToolType.CHARCOAL_STICK,
      DrawingToolType.SANGUINE,
      DrawingToolType.CONTE,
      DrawingToolType.COLORED_PENCIL,
      DrawingToolType.CHARCOAL -> {
        drawTexturedDryMediaStick(
          canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, paperTexture, xfermode
        )
      }
      DrawingToolType.HATCHING -> {
        drawMultiFiberHatching(
          canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, paperTexture, xfermode
        )
      }
      DrawingToolType.DIP_PEN -> {
        drawTaperedInkRibbon(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, xfermode, haloAlpha = 0.14f)
      }
      DrawingToolType.BRUSH_PEN -> {
        drawTaperedInkRibbon(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, xfermode, haloAlpha = 0.22f)
      }
      DrawingToolType.HAIR_PEN -> {
        drawTaperedInkRibbon(canvas, pts, scale, (baseWidth * 0.78f).coerceIn(0.45f * scale, 2.8f * scale), effectiveAlpha, opaqueRgb, grade, xfermode, haloAlpha = 0f)
      }
      DrawingToolType.TECH_PEN -> {
        drawSmoothUniformPath(canvas, pts, scale, baseWidth.coerceAtLeast(0.75f * scale), effectiveAlpha, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
      }
      DrawingToolType.PEN -> {
        drawSmoothUniformPath(canvas, pts, scale, baseWidth.coerceAtLeast(0.95f * scale), effectiveAlpha, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
      }
      DrawingToolType.HIGHLIGHT_PEN -> {
        drawSmoothUniformPath(canvas, pts, scale, (baseWidth * 1.55f).coerceAtLeast(2.0f * scale), effectiveAlpha * 0.36f, AndroidColor.WHITE, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
        drawSmoothUniformPath(canvas, pts, scale, baseWidth.coerceAtLeast(1.0f * scale), effectiveAlpha, AndroidColor.WHITE, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
      }
      DrawingToolType.WATERCOLOR -> {
        val path = buildSmoothPath(pts, scale)
        drawToothedPathPass(canvas, path, (baseWidth * 2.15f).coerceAtLeast(7f * scale), effectiveAlpha * 0.13f, opaqueRgb, paperTexture, 0.30f, true, xfermode)
        drawToothedPathPass(canvas, path, (baseWidth * 1.38f).coerceAtLeast(4f * scale), effectiveAlpha * 0.26f, opaqueRgb, paperTexture, 0.25f, true, xfermode)
        drawSmoothUniformPath(canvas, pts, scale, baseWidth.coerceAtLeast(2.2f * scale), effectiveAlpha * 0.38f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
      }
      DrawingToolType.AIRBRUSH -> {
        val path = buildSmoothPath(pts, scale)
        drawSmoothPathObj(canvas, path, (baseWidth * 2.6f).coerceAtLeast(12f * scale), effectiveAlpha * 0.08f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
        drawSmoothPathObj(canvas, path, (baseWidth * 1.6f).coerceAtLeast(7f * scale), effectiveAlpha * 0.15f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
        drawSmoothPathObj(canvas, path, baseWidth.coerceAtLeast(3.5f * scale), effectiveAlpha * 0.28f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
      }
      DrawingToolType.BLENDER -> {
        drawSmudgeBlender(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, paperTexture, xfermode)
      }
      DrawingToolType.MARKER -> {
        drawSmoothUniformPath(canvas, pts, scale, baseWidth.coerceAtLeast(3.8f * scale), effectiveAlpha * 0.64f, opaqueRgb, Paint.Cap.SQUARE, Paint.Join.BEVEL, xfermode)
      }
      DrawingToolType.NEON_GLOW -> {
        val path = buildSmoothPath(pts, scale)
        drawSmoothPathObj(canvas, path, (baseWidth * 3.4f).coerceAtLeast(12f * scale), effectiveAlpha * 0.18f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
        drawSmoothPathObj(canvas, path, (baseWidth * 2.0f).coerceAtLeast(7f * scale), effectiveAlpha * 0.42f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
        drawSmoothPathObj(canvas, path, (baseWidth * 1.15f).coerceAtLeast(3.5f * scale), effectiveAlpha * 0.85f, opaqueRgb, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
        drawSmoothPathObj(canvas, path, (baseWidth * 0.45f).coerceAtLeast(1.2f * scale), effectiveAlpha * 0.95f, AndroidColor.WHITE, Paint.Cap.ROUND, Paint.Join.ROUND, xfermode)
      }
      DrawingToolType.FLAT_BRISTLE -> {
        drawFlatBristleBrush(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, paperTexture, xfermode)
      }
      DrawingToolType.DRY_FAN_BRUSH -> {
        drawDryFanBrush(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, paperTexture, xfermode)
      }
      DrawingToolType.PALETTE_KNIFE -> {
        drawPaletteKnifeStroke(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, paperTexture, xfermode)
      }
      DrawingToolType.OIL_PASTEL -> {
        drawTexturedDryMediaStick(canvas, pts, scale, baseWidth * 1.08f, effectiveAlpha, opaqueRgb, grade, paperTexture, xfermode)
        val path = buildSmoothPath(pts, scale)
        drawToothedPathPass(canvas, path, (baseWidth * 0.88f).coerceAtLeast(2.5f * scale), effectiveAlpha * 0.56f, opaqueRgb, paperTexture, 0.28f, true, xfermode)
      }
      DrawingToolType.SOFT_CHALK -> {
        val path = buildSmoothPath(pts, scale)
        drawToothedPathPass(canvas, path, (baseWidth * 1.65f).coerceAtLeast(6f * scale), effectiveAlpha * 0.24f, opaqueRgb, paperTexture, 0.14f, true, xfermode)
        drawTexturedDryMediaStick(canvas, pts, scale, baseWidth, effectiveAlpha * 0.78f, opaqueRgb, grade, paperTexture, xfermode)
      }
      DrawingToolType.METALLIC_GOLD_PEN -> {
        drawMetallicGoldInk(canvas, pts, scale, baseWidth, effectiveAlpha, opaqueRgb, grade, xfermode)
      }
      DrawingToolType.ERASER -> {
        drawEraserStroke(canvas, pts, scale, baseWidth, effectiveAlpha, xfermode, eraseAsClear, eraserColor)
      }
    }
  }

  /**
   * Authentic flat-nib qalam calligraphy renderer driven by nib angle (0..90°) and nib width ratio.
   * Produces genuine thick-thin Arabic/Bangla calligraphy strokes identically on canvas and video.
   */
  private fun drawCalligraphyNibRibbon(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    nibAngleDeg: Float,
    nibWidthRatio: Float,
    toothSensitivity: Float,
    paperTexture: PaperTextureType,
    pressureToOpacity: Boolean,
    scatter: Float,
    spacing: Float,
    xfermode: PorterDuffXfermode?
  ) {
    val stepPx = (baseWidth * spacing.coerceIn(0.06f, 0.6f)).coerceIn(0.8f * scale, 4.5f * scale)
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = stepPx)
    if (samples.isEmpty()) return

    val rad = Math.toRadians(nibAngleDeg.coerceIn(0f, 90f).toDouble())
    val nibUx = cos(rad).toFloat()
    val nibUy = -sin(rad).toFloat()
    val nibNx = -nibUy
    val nibNy = nibUx
    val halfThick = (baseWidth * nibWidthRatio.coerceIn(0.12f, 0.90f) * 0.5f).coerceAtLeast(0.45f * scale)

    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = opaqueRgb
      if (xfermode != null) this.xfermode = xfermode
    }
    if (toothSensitivity > 0.25f) {
      val shader = getToothShaders(paperTexture).richShader
      paint.shader = shader
      paint.colorFilter = PorterDuffColorFilter(opaqueRgb, PorterDuff.Mode.SRC_IN)
    }

    val quad = Path()
    for (i in 0 until samples.size - 1) {
      val a = samples[i]
      val b = samples[i + 1]
      val halfW = (baseWidth * 0.5f) * (0.62f + 0.52f * a.pressure)
      val segAlpha = if (pressureToOpacity) {
        (alpha * (0.35f + 0.65f * a.pressure)).coerceIn(0f, 1f)
      } else {
        alpha
      }
      paint.alpha = (segAlpha * 255f).toInt().coerceIn(0, 255)
      val jitter = if (scatter > 0.02f) sin((i * 12.9898).toDouble()).toFloat() * scatter * baseWidth * 0.35f else 0f
      val ox = nibNx * jitter
      val oy = nibNy * jitter

      quad.reset()
      quad.moveTo(a.x - nibUx * halfW + ox, a.y - nibUy * halfW + oy)
      quad.lineTo(a.x + nibUx * halfW + ox, a.y + nibUy * halfW + oy)
      quad.lineTo(b.x + nibUx * halfW + ox, b.y + nibUy * halfW + oy)
      quad.lineTo(b.x - nibUx * halfW + ox, b.y - nibUy * halfW + oy)
      quad.close()
      canvas.drawPath(quad, paint)

      // Subtle nib thickness cap so thin strokes never break apart
      val cx = a.x + ox
      val cy = a.y + oy
      canvas.save()
      canvas.translate(cx, cy)
      canvas.rotate(-nibAngleDeg)
      canvas.drawRect(-halfW, -halfThick, halfW, halfThick, paint)
      canvas.restore()
    }
  }

  private fun drawScatteredCustomDabs(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    scatter: Float,
    spacing: Float,
    rotationDeg: Float,
    pressureToOpacity: Boolean,
    strokeSeed: Int,
    xfermode: PorterDuffXfermode?
  ) {
    val stepPx = (baseWidth * spacing.coerceIn(0.08f, 1.5f)).coerceIn(2.0f * scale, 48f * scale)
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = stepPx)
    if (samples.isEmpty()) return
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      color = opaqueRgb
      if (xfermode != null) this.xfermode = xfermode
    }
    val maxSpread = scatter.coerceIn(0f, 1f) * baseWidth * 1.4f
    for ((i, s) in samples.withIndex()) {
      val h1 = hash01(i, strokeSeed, 17) * 2f - 1f
      val h2 = hash01(i, strokeSeed, 53) * 2f - 1f
      val dx = h1 * maxSpread
      val dy = h2 * maxSpread
      val r = (baseWidth * 0.5f * (0.45f + 0.70f * s.pressure)).coerceAtLeast(0.8f * scale)
      val dabAlpha = if (pressureToOpacity) (alpha * (0.25f + 0.75f * s.pressure)) else alpha
      paint.alpha = (dabAlpha * 255f).toInt().coerceIn(0, 255)
      if (rotationDeg > 1f) {
        canvas.save()
        canvas.translate(s.x + dx, s.y + dy)
        canvas.rotate(rotationDeg + h1 * 18f)
        canvas.drawOval(RectF(-r, -r * 0.58f, r, r * 0.58f), paint)
        canvas.restore()
      } else {
        canvas.drawCircle(s.x + dx, s.y + dy, r, paint)
      }
    }
  }

  private fun drawFlatBristleBrush(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = (baseWidth * 0.45f).coerceIn(2.0f * scale, 10f * scale))
    if (samples.size < 2) return
    val baseR = AndroidColor.red(opaqueRgb)
    val baseG = AndroidColor.green(opaqueRgb)
    val baseB = AndroidColor.blue(opaqueRgb)
    val strandCount = 11
    val strandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.SQUARE
      strokeJoin = Paint.Join.ROUND
      this.xfermode = xfermode
    }
    // Under-coat rich body pass with paper tooth
    drawToothedPathPass(canvas, buildSmoothPath(rawPts, scale), baseWidth * 0.96f, alpha * 0.36f, opaqueRgb, paperTexture, 0.42f, true, xfermode)
    for (sIdx in 0 until strandCount) {
      val frac = (sIdx.toFloat() / (strandCount - 1)) * 2f - 1f
      val offsetDist = frac * (baseWidth * 0.46f)
      val path = Path()
      for (i in samples.indices) {
        val sp = samples[i]
        val wMul = 0.72f + sp.pressure * 0.42f
        val px = sp.x + sp.nx * offsetDist * wMul
        val py = sp.y + sp.ny * offsetDist * wMul
        if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
      }
      val ridgeShift = ((sIdx % 3) - 1) * 18
      val r = (baseR + ridgeShift).coerceIn(0, 255)
      val g = (baseG + ridgeShift).coerceIn(0, 255)
      val b = (baseB + ridgeShift).coerceIn(0, 255)
      strandPaint.color = AndroidColor.argb(((alpha * (0.62f + (sIdx % 2) * 0.24f)) * 255f).toInt().coerceIn(0, 255), r, g, b)
      strandPaint.strokeWidth = (baseWidth / strandCount * 1.45f).coerceAtLeast(1.1f * scale)
      canvas.drawPath(path, strandPaint)
    }
  }

  private fun drawDryFanBrush(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = (baseWidth * 0.40f).coerceIn(1.8f * scale, 8f * scale))
    if (samples.size < 2) return
    val bristleCount = 14
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.ROUND
      this.xfermode = xfermode
    }
    for (bIdx in 0 until bristleCount) {
      val frac = (bIdx.toFloat() / (bristleCount - 1)) * 2f - 1f
      val seed = bIdx * 17 + 3
      val bristleW = (baseWidth * (0.045f + (bIdx % 3) * 0.018f)).coerceAtLeast(0.8f * scale)
      p.strokeWidth = bristleW
      for (i in 1 until samples.size) {
        val prev = samples[i - 1]
        val cur = samples[i]
        val hash = ((i * 73856093) xor (seed * 19349663)) and 0xFF
        val skipThreshold = (118 + (i * 40 / samples.size.coerceAtLeast(1))).coerceAtMost(195)
        if (hash > skipThreshold) continue
        val spread = baseWidth * (0.50f + cur.pressure * 0.25f)
        val x0 = prev.x + prev.nx * frac * spread
        val y0 = prev.y + prev.ny * frac * spread
        val x1 = cur.x + cur.nx * frac * spread
        val y1 = cur.y + cur.ny * frac * spread
        val aInt = (alpha * (0.35f + (hash / 255f) * 0.55f) * 255f).toInt().coerceIn(0, 255)
        p.color = AndroidColor.argb(aInt, AndroidColor.red(opaqueRgb), AndroidColor.green(opaqueRgb), AndroidColor.blue(opaqueRgb))
        canvas.drawLine(x0, y0, x1, y1, p)
      }
    }
  }

  private fun drawPaletteKnifeStroke(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = (baseWidth * 0.35f).coerceIn(1.8f * scale, 9f * scale))
    if (samples.size < 2) return
    val baseR = AndroidColor.red(opaqueRgb)
    val baseG = AndroidColor.green(opaqueRgb)
    val baseB = AndroidColor.blue(opaqueRgb)
    val bodyPath = buildSmoothPath(rawPts, scale)
    // Heavy beveled impasto under-shadow
    val shPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeCap = Paint.Cap.SQUARE
      strokeJoin = Paint.Join.BEVEL
      strokeWidth = baseWidth * 1.06f
      color = AndroidColor.argb((alpha * 68f).toInt().coerceIn(0, 90), (baseR * 0.45f).toInt(), (baseG * 0.45f).toInt(), (baseB * 0.45f).toInt())
      this.xfermode = xfermode
    }
    canvas.save()
    canvas.translate(1.4f * scale, 1.8f * scale)
    canvas.drawPath(bodyPath, shPaint)
    canvas.restore()
    // Thick scraped blade deposit
    drawToothedPathPass(canvas, bodyPath, baseWidth, alpha * 0.94f, opaqueRgb, paperTexture, 0.56f, true, xfermode)
    // Sharp metallic blade edge highlight ridge
    val ridgePath = Path()
    for (i in samples.indices) {
      val sp = samples[i]
      val rx = sp.x - sp.nx * baseWidth * 0.38f
      val ry = sp.y - sp.ny * baseWidth * 0.38f
      if (i == 0) ridgePath.moveTo(rx, ry) else ridgePath.lineTo(rx, ry)
    }
    canvas.drawPath(
      ridgePath,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.SQUARE
        strokeWidth = (baseWidth * 0.14f).coerceAtLeast(1.0f * scale)
        color = AndroidColor.argb((alpha * 118f).toInt().coerceIn(0, 145), (baseR + 48).coerceAtMost(255), (baseG + 48).coerceAtMost(255), (baseB + 48).coerceAtMost(255))
        this.xfermode = xfermode
      }
    )
  }

  private fun drawMetallicGoldInk(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    xfermode: PorterDuffXfermode?
  ) {
    // Rich warm metallic bronze shadow base
    val bronze = AndroidColor.rgb(148, 108, 22)
    drawTaperedInkRibbon(canvas, rawPts, scale, baseWidth * 1.18f, alpha * 0.72f, bronze, grade, xfermode, haloAlpha = 0.22f)
    // Core liquid gold body
    val goldCore = AndroidColor.rgb(218, 176, 52)
    drawTaperedInkRibbon(canvas, rawPts, scale, baseWidth * 0.94f, alpha, goldCore, grade, xfermode, haloAlpha = 0.10f)
    // Shimmering champagne specular highlight along upper-left edge
    val pts = rawPts
    val path = Path()
    val ox = -baseWidth * 0.12f
    val oy = -baseWidth * 0.14f
    path.moveTo(pts[0].offset.x * scale + ox, pts[0].offset.y * scale + oy)
    for (i in 1 until pts.size) {
      path.lineTo(pts[i].offset.x * scale + ox, pts[i].offset.y * scale + oy)
    }
    canvas.drawPath(
      path,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = (baseWidth * 0.28f).coerceAtLeast(0.8f * scale)
        color = AndroidColor.argb((alpha * 210f).toInt().coerceIn(0, 220), 255, 245, 198)
        this.xfermode = xfermode
      }
    )
  }

  // =========================================================================
  // 1. REALISTIC GRAPHITE & MECHANICAL PENCILS (Tapered Ribbon + Tooth Mask)
  // =========================================================================
  private fun drawTaperedGraphitePencil(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = (baseWidth * 0.85f).coerceIn(2.0f * scale, 10f * scale))
    if (samples.size < 2) return

    val totalLen = samples.last().dist.coerceAtLeast(1f)
    val startTaperPx = min(totalLen * grade.taperStart.coerceIn(0f, 0.42f), max(baseWidth * 7.5f, 38f * scale))
    val endTaperPx = min(totalLen * grade.taperEnd.coerceIn(0f, 0.44f), max(baseWidth * 10.5f, 54f * scale))

    val useTooth = paperTexture.toothGrain > 0.01f && grade.toothSensitivity > 0.05f
    val toothShaders = if (useTooth) getToothShaders(paperTexture) else null
    val toothScale = paperToothScale(scale, paperTexture) * (0.86f + grade.toothSensitivity * 0.28f)
    val toothWeight = (paperTexture.toothGrain * grade.toothSensitivity).coerceIn(0f, 1f)

    // Pass 1: Soft graphite powder halo along paper bumps (lightest layer)
    if (grade.shadowAlphaMultiplier > 0.02f) {
      val haloPath = buildVariableWidthRibbon(
        samples = samples,
        totalLen = totalLen,
        startTaperPx = startTaperPx,
        endTaperPx = endTaperPx,
        baseWidth = baseWidth * (grade.shadowWidthMultiplier + grade.grain * 0.22f),
        minWidthScale = 0.20f,
        maxWidthScale = 1.18f
      )
      val haloAlpha = (effectiveAlpha * (grade.shadowAlphaMultiplier * 0.62f) * grade.buildupRate).coerceIn(0f, 0.55f)
      fillRibbon(canvas, haloPath, opaqueRgb, haloAlpha, toothShaders?.openShader, toothScale, xfermode)
    }

    // Pass 2: Primary textured graphite body masked by open paper-tooth peaks
    val bodyPath = buildVariableWidthRibbon(
      samples = samples,
      totalLen = totalLen,
      startTaperPx = startTaperPx,
      endTaperPx = endTaperPx,
      baseWidth = baseWidth,
      minWidthScale = 0.16f,
      maxWidthScale = 1.24f
    )
    // Higher toothWeight leaves more delicate paper valley airiness on the body pass
    val bodyAlpha = (effectiveAlpha * (0.64f + grade.buildupRate * 0.30f - toothWeight * 0.14f)).coerceIn(0.06f, 0.96f)
    fillRibbon(canvas, bodyPath, opaqueRgb, bodyAlpha, toothShaders?.openShader, toothScale, xfermode)

    // Pass 3: Dense pressed inner core using fuller paper-tooth shader so heavy strokes fill valleys
    val corePath = buildVariableWidthRibbon(
      samples = samples,
      totalLen = totalLen,
      startTaperPx = startTaperPx * 1.12f,
      endTaperPx = endTaperPx * 1.12f,
      baseWidth = (baseWidth * 0.52f).coerceAtLeast(0.55f * scale),
      minWidthScale = 0.14f,
      maxWidthScale = 1.22f
    )
    val avgPressure = samples.fold(0f) { acc, s -> acc + s.pressure } / samples.size
    val coreAlpha = (effectiveAlpha * grade.coreAlpha * (0.45f + avgPressure * 0.50f) * grade.buildupRate).coerceIn(0.08f, 0.98f)
    fillRibbon(
      canvas,
      corePath,
      opaqueRgb,
      coreAlpha,
      if (toothWeight > 0.36f) toothShaders?.richShader else null,
      toothScale,
      xfermode
    )

    // Pass 4: Subtle tooth micro-flakes on softer high-grain graphite (B..9B)
    if (grade.grain >= 0.38f) {
      val flakePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = opaqueRgb
        alpha = ((effectiveAlpha * (0.14f + grade.grain * 0.24f)) * 255).toInt().coerceIn(0, 255)
        this.xfermode = xfermode
      }
      val step = (samples.size / 36).coerceIn(1, 3)
      for (i in 0 until samples.size step step) {
        val sp = samples[i]
        val env = taperEnvelope(sp.dist, totalLen, startTaperPx, endTaperPx)
        if (env < 0.25f) continue
        val seed = ((sp.x * 37f + sp.y * 19f + i * 29f).toInt() and 0x7FFFFFFF)
        val spread = baseWidth * (0.55f + sp.pressure * 0.55f)
        val jx = ((seed % 100) / 100f - 0.5f) * spread
        val jy = (((seed / 100) % 100) / 100f - 0.5f) * spread
        val r = (baseWidth * 0.10f * (0.65f + (seed % 5) * 0.12f)).coerceIn(0.4f * scale, 1.8f * scale)
        canvas.drawCircle(sp.x + jx, sp.y + jy, r, flakePaint)
      }
    }
  }

  // =========================================================================
  // 2. BROAD DRY-MEDIA STICKS (Graphite Stick, Flat Shading, Charcoal, Sanguine, Conté, Colored)
  // =========================================================================
  private fun drawTexturedDryMediaStick(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val isBroadStick = grade.flatAspectRatio >= 1.55f
    val spacing = (baseWidth * if (isBroadStick) 0.22f else 0.28f).coerceIn(1.2f * scale, 4.8f * scale)
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = spacing)
    if (samples.size < 2) return

    val totalLen = samples.last().dist.coerceAtLeast(1f)
    val startTaperPx = min(totalLen * grade.taperStart, max(baseWidth * 4.5f, 26f * scale))
    val endTaperPx = min(totalLen * grade.taperEnd, max(baseWidth * 6.0f, 36f * scale))

    val toothShaders = getToothShaders(paperTexture)
    val toothScale = paperToothScale(scale, paperTexture) * if (isBroadStick) 1.08f else 0.96f

    // Base textured paint modulated by seamless paper-tooth shader
    val openPaint = makeToothedPaint(opaqueRgb, 1f, toothShaders.openShader, toothScale, xfermode)
    val richPaint = makeToothedPaint(opaqueRgb, 1f, toothShaders.richShader, toothScale, xfermode)

    val dabRect = RectF()
    val fixedTiltDeg = when (grade.toolType) {
      DrawingToolType.GRAPHITE_STICK -> -34f
      DrawingToolType.CHARCOAL_STICK -> -28f
      DrawingToolType.SANGUINE -> -38f
      else -> -32f
    }

    // Per-dab spacing normalization keeps overlapping buildup smooth and consistent regardless of stroke speed
    val baseDabAlpha = when (grade.toolType) {
      DrawingToolType.GRAPHITE_STICK -> 0.14f
      DrawingToolType.CHARCOAL_STICK -> 0.24f
      DrawingToolType.SANGUINE -> 0.22f
      DrawingToolType.COLORED_PENCIL -> 0.26f
      DrawingToolType.CONTE -> 0.28f
      else -> 0.24f
    }

    for (i in samples.indices) {
      val sp = samples[i]
      val env = taperEnvelope(sp.dist, totalLen, startTaperPx, endTaperPx)
      val p = (0.18f + 0.82f * sp.pressure) * (0.28f + 0.72f * env)
      val w = (baseWidth * (0.42f + p * 0.78f)).coerceAtLeast(1.0f * scale)
      val major = w * grade.flatAspectRatio
      val minor = (w * if (isBroadStick) 0.42f else 0.82f).coerceAtLeast(1.0f * scale)

      val alphaNorm = (effectiveAlpha * baseDabAlpha * (0.45f + p * 0.85f) * (0.55f + grade.buildupRate * 0.45f))
        .coerceIn(0.02f, 0.72f)

      val seed = ((sp.x * 17f + sp.y * 23f + i * 13f).toInt() and 0x7FFFFFFF)
      val jitterX = ((seed % 100) / 100f - 0.5f) * minor * 0.25f
      val jitterY = (((seed / 100) % 100) / 100f - 0.5f) * minor * 0.25f

      val useRich = sp.pressure > 0.68f && grade.toolType != DrawingToolType.GRAPHITE_STICK
      val dabPaint = if (useRich) richPaint else openPaint
      dabPaint.alpha = (alphaNorm * 255f).toInt().coerceIn(2, 255)

      canvas.save()
      canvas.translate(sp.x + jitterX, sp.y + jitterY)
      if (isBroadStick) {
        canvas.rotate(fixedTiltDeg)
      }
      dabRect.set(-major / 2f, -minor / 2f, major / 2f, minor / 2f)
      val corner = minor * 0.45f
      canvas.drawRoundRect(dabRect, corner, corner, dabPaint)
      canvas.restore()
    }

    // Subtle crisp core ribbon for Charcoal Pencil & Conté so contours stay readable
    if (grade.toolType == DrawingToolType.CHARCOAL || grade.toolType == DrawingToolType.CONTE) {
      val corePath = buildVariableWidthRibbon(
        samples = samples,
        totalLen = totalLen,
        startTaperPx = startTaperPx * 1.1f,
        endTaperPx = endTaperPx * 1.1f,
        baseWidth = (baseWidth * 0.46f).coerceAtLeast(0.8f * scale),
        minWidthScale = 0.16f,
        maxWidthScale = 1.15f
      )
      val coreAlpha = (effectiveAlpha * 0.42f * grade.coreAlpha).coerceIn(0.05f, 0.72f)
      fillRibbon(canvas, corePath, opaqueRgb, coreAlpha, toothShaders.richShader, toothScale, xfermode)
    }

    // Media-specific surface dust / wax crumb / chalk edge texture
    if (grade.toolType == DrawingToolType.CHARCOAL_STICK ||
      grade.toolType == DrawingToolType.SANGUINE ||
      grade.toolType == DrawingToolType.COLORED_PENCIL
    ) {
      val dustAlphaFactor = when (grade.toolType) {
        DrawingToolType.CHARCOAL_STICK -> 0.24f
        DrawingToolType.SANGUINE -> 0.19f
        else -> 0.14f // subtle waxy pigment flecks for Colored Pencil
      }
      val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = opaqueRgb
        alpha = ((effectiveAlpha * dustAlphaFactor * (0.6f + grade.grain * 0.4f)) * 255f).toInt().coerceIn(0, 255)
        this.xfermode = xfermode
      }
      val dustStep = (samples.size / 42).coerceIn(1, 3)
      val scatterMult = if (isBroadStick) grade.flatAspectRatio * 0.58f else 0.72f
      for (i in 0 until samples.size step dustStep) {
        val sp = samples[i]
        val env = taperEnvelope(sp.dist, totalLen, startTaperPx, endTaperPx)
        if (env < 0.2f) continue
        val seed = ((sp.x * 53f + sp.y * 31f + i * 19f).toInt() and 0x7FFFFFFF)
        val dx = ((seed % 100) / 100f - 0.5f) * baseWidth * scatterMult
        val dy = (((seed / 100) % 100) / 100f - 0.5f) * baseWidth * scatterMult
        val r = (baseWidth * (0.055f + (seed % 4) * 0.022f)).coerceIn(0.35f * scale, 1.9f * scale)
        canvas.drawCircle(sp.x + dx, sp.y + dy, r, dustPaint)
      }
    }
  }

  // =========================================================================
  // 3. MULTI-FIBER CROSS-HATCHING PENCIL
  // =========================================================================
  private fun drawMultiFiberHatching(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = 3.6f * scale)
    if (samples.size < 2) return

    val totalLen = samples.last().dist.coerceAtLeast(1f)
    val startTaperPx = min(totalLen * grade.taperStart, 36f * scale)
    val endTaperPx = min(totalLen * grade.taperEnd, 46f * scale)
    val toothShaders = if (paperTexture.toothGrain > 0.01f) getToothShaders(paperTexture) else null
    val toothScale = paperToothScale(scale, paperTexture)

    val fiberCount = 4
    val spread = baseWidth * 0.85f
    val fiberWidth = (baseWidth * 0.22f).coerceIn(0.55f * scale, 2.2f * scale)
    val alphas = floatArrayOf(0.54f, 0.82f, 0.68f, 0.48f)

    for (f in 0 until fiberCount) {
      val frac = if (fiberCount == 1) 0f else (f.toFloat() / (fiberCount - 1)) - 0.5f
      val offsetDist = frac * spread
      val shifted = samples.map { sp ->
        sp.copy(
          x = sp.x + sp.nx * offsetDist,
          y = sp.y + sp.ny * offsetDist
        )
      }
      val ribbon = buildVariableWidthRibbon(
        samples = shifted,
        totalLen = totalLen,
        startTaperPx = startTaperPx * (0.9f + f * 0.08f),
        endTaperPx = endTaperPx * (0.9f + (fiberCount - f) * 0.06f),
        baseWidth = fiberWidth,
        minWidthScale = 0.14f,
        maxWidthScale = 1.15f
      )
      val a = (effectiveAlpha * alphas[f] * grade.buildupRate).coerceIn(0.05f, 0.85f)
      fillRibbon(canvas, ribbon, opaqueRgb, a, toothShaders?.openShader, toothScale, xfermode)
    }
  }

  // =========================================================================
  // 4. TAPERED INK / CALLIGRAPHY RIBBONS (Dip Pen, Brush Pen, Hair Pen)
  // =========================================================================
  private fun drawTaperedInkRibbon(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    xfermode: PorterDuffXfermode?,
    haloAlpha: Float
  ) {
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = 3.2f * scale)
    if (samples.size < 2) return
    val totalLen = samples.last().dist.coerceAtLeast(1f)
    val startTaperPx = min(totalLen * grade.taperStart, max(baseWidth * 7f, 34f * scale))
    val endTaperPx = min(totalLen * grade.taperEnd, max(baseWidth * 9.5f, 52f * scale))

    if (haloAlpha > 0.01f) {
      val halo = buildVariableWidthRibbon(samples, totalLen, startTaperPx, endTaperPx, baseWidth * 1.24f, 0.14f, 1.32f)
      fillRibbon(canvas, halo, opaqueRgb, (effectiveAlpha * haloAlpha).coerceIn(0f, 0.45f), null, 1f, xfermode)
    }
    val ribbon = buildVariableWidthRibbon(samples, totalLen, startTaperPx, endTaperPx, baseWidth, 0.12f, 1.36f)
    fillRibbon(canvas, ribbon, opaqueRgb, effectiveAlpha, null, 1f, xfermode)
  }

  // =========================================================================
  // 4b. VELVETY GRAPHITE BLENDING STUMP / SMUDGE
  // =========================================================================
  private fun drawSmudgeBlender(
    canvas: Canvas,
    rawPts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val spacing = (baseWidth * 0.30f).coerceIn(2.0f * scale, 7.5f * scale)
    val samples = buildSmoothedSamples(rawPts, scale, maxSpacingPx = spacing)
    if (samples.size < 2) return

    val totalLen = samples.last().dist.coerceAtLeast(1f)
    val startTaperPx = min(totalLen * grade.taperStart.coerceIn(0.08f, 0.35f), max(baseWidth * 4.5f, 28f * scale))
    val endTaperPx = min(totalLen * grade.taperEnd.coerceIn(0.10f, 0.38f), max(baseWidth * 5.5f, 36f * scale))
    val toothShaders = getToothShaders(paperTexture)
    val toothScale = paperToothScale(scale, paperTexture) * 1.12f
    val blurRadius = (baseWidth * 0.42f).coerceIn(1.5f * scale, 18f * scale)

    // Pass 1: Soft directional feathered smudge haze (creates velvety paper-stump glow)
    val hazeRibbon = buildVariableWidthRibbon(
      samples = samples,
      totalLen = totalLen,
      startTaperPx = startTaperPx,
      endTaperPx = endTaperPx,
      baseWidth = (baseWidth * 2.15f).coerceAtLeast(5.0f * scale),
      minWidthScale = 0.25f,
      maxWidthScale = 1.25f
    )
    val hazePaint = makeToothedPaint(
      opaqueRgb = opaqueRgb,
      alpha = (effectiveAlpha * 0.16f * grade.buildupRate).coerceIn(0.02f, 0.34f),
      shader = toothShaders.openShader,
      toothScale = toothScale,
      xfermode = xfermode
    ).apply {
      maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
    }
    canvas.drawPath(hazeRibbon, hazePaint)

    // Pass 2: Overlapping elliptical stump dabs pulling graphite gently across the tooth
    val dabPaint = makeToothedPaint(
      opaqueRgb = opaqueRgb,
      alpha = 1f,
      shader = toothShaders.richShader,
      toothScale = toothScale * 0.94f,
      xfermode = xfermode
    ).apply {
      maskFilter = BlurMaskFilter((blurRadius * 0.55f).coerceAtLeast(1.0f), BlurMaskFilter.Blur.NORMAL)
    }
    val dabRect = RectF()
    for (i in samples.indices) {
      val sp = samples[i]
      val env = taperEnvelope(sp.dist, totalLen, startTaperPx, endTaperPx)
      val p = (0.20f + 0.80f * sp.pressure) * (0.25f + 0.75f * env)
      val w = (baseWidth * (0.75f + p * 0.65f)).coerceAtLeast(2.2f * scale)
      val major = w * 1.45f
      val minor = w * 0.78f
      val angleDeg = Math.toDegrees(kotlin.math.atan2(sp.nx.toDouble(), (-sp.ny).toDouble())).toFloat()
      dabPaint.alpha = ((effectiveAlpha * 0.11f * (0.45f + p * 0.75f) * grade.buildupRate).coerceIn(0.01f, 0.26f) * 255f).toInt()
      canvas.save()
      canvas.translate(sp.x, sp.y)
      canvas.rotate(angleDeg)
      dabRect.set(-major / 2f, -minor / 2f, major / 2f, minor / 2f)
      canvas.drawOval(dabRect, dabPaint)
      canvas.restore()
    }
  }

  // =========================================================================
  // 5. SINGLE-TAP DOT
  // =========================================================================
  private fun drawSingleTapDot(
    canvas: Canvas,
    pt: StrokePoint,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    opaqueRgb: Int,
    grade: PencilGrade,
    paperTexture: PaperTextureType,
    xfermode: PorterDuffXfermode?
  ) {
    val cx = pt.offset.x * scale
    val cy = pt.offset.y * scale
    val r = (baseWidth * (0.45f + pt.pressure * 0.42f) / 2f).coerceAtLeast(0.55f * scale)
    val isPencilLike = PencilPalette.isPencilTool(grade.toolType) || grade.toolType == DrawingToolType.CHARCOAL
    val toothShaders = if (isPencilLike && paperTexture.toothGrain > 0.01f) getToothShaders(paperTexture) else null
    val toothScale = paperToothScale(scale, paperTexture)

    if (grade.toolType == DrawingToolType.HIGHLIGHT_PEN) {
      val g = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        alpha = ((effectiveAlpha * 0.42f) * 255).toInt().coerceIn(0, 255)
        this.xfermode = xfermode
      }
      canvas.drawCircle(cx, cy, (baseWidth * 1.2f).coerceAtLeast(1.4f * scale), g)
      val c = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        alpha = (effectiveAlpha * 255).toInt().coerceIn(0, 255)
        this.xfermode = xfermode
      }
      canvas.drawCircle(cx, cy, r.coerceAtLeast(0.75f * scale), c)
      return
    }

    if (toothShaders != null) {
      val shadow = makeToothedPaint(opaqueRgb, (effectiveAlpha * grade.shadowAlphaMultiplier * 0.7f).coerceIn(0f, 0.6f), toothShaders.openShader, toothScale, xfermode)
      canvas.drawCircle(cx, cy, (r * grade.shadowWidthMultiplier).coerceAtLeast(1.0f * scale), shadow)
      val body = makeToothedPaint(opaqueRgb, (effectiveAlpha * 0.85f).coerceIn(0f, 1f), toothShaders.richShader, toothScale, xfermode)
      canvas.drawCircle(cx, cy, r, body)
    } else {
      val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = opaqueRgb
        alpha = (effectiveAlpha * 255).toInt().coerceIn(0, 255)
        this.xfermode = xfermode
      }
      canvas.drawCircle(cx, cy, r, dot)
    }
  }

  // =========================================================================
  // GEOMETRY & SHADER HELPERS
  // =========================================================================
  private fun buildSmoothedSamples(
    pts: List<StrokePoint>,
    scale: Float,
    maxSpacingPx: Float
  ): List<SamplePt> {
    if (pts.isEmpty()) return emptyList()
    if (pts.size == 1) {
      return listOf(SamplePt(pts[0].offset.x * scale, pts[0].offset.y * scale, pts[0].pressure, 0f, -1f, 0f))
    }

    val rawX = ArrayList<Float>(pts.size * 2)
    val rawY = ArrayList<Float>(pts.size * 2)
    val rawP = ArrayList<Float>(pts.size * 2)

    fun pushPt(x: Float, y: Float, p: Float) {
      if (rawX.isNotEmpty()) {
        val d = hypot(x - rawX.last(), y - rawY.last())
        if (d < 0.25f) return
      }
      rawX.add(x)
      rawY.add(y)
      rawP.add(p.coerceIn(0.12f, 1.0f))
    }

    pushPt(pts[0].offset.x * scale, pts[0].offset.y * scale, pts[0].pressure)
    if (pts.size == 2) {
      val x0 = pts[0].offset.x * scale
      val y0 = pts[0].offset.y * scale
      val x1 = pts[1].offset.x * scale
      val y1 = pts[1].offset.y * scale
      val d = hypot(x1 - x0, y1 - y0)
      val steps = ceil((d / maxSpacingPx).toDouble()).toInt().coerceIn(2, 24)
      for (s in 1..steps) {
        val t = s.toFloat() / steps
        pushPt(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, pts[0].pressure + (pts[1].pressure - pts[0].pressure) * t)
      }
    } else {
      var prevX = pts[0].offset.x * scale
      var prevY = pts[0].offset.y * scale
      var prevP = pts[0].pressure
      for (i in 1 until pts.size - 1) {
        val cx = pts[i].offset.x * scale
        val cy = pts[i].offset.y * scale
        val cp = pts[i].pressure
        val nx = ((pts[i].offset.x + pts[i + 1].offset.x) * 0.5f) * scale
        val ny = ((pts[i].offset.y + pts[i + 1].offset.y) * 0.5f) * scale
        val np = (cp + pts[i + 1].pressure) * 0.5f

        val segLen = hypot(cx - prevX, cy - prevY) + hypot(nx - cx, ny - cy)
        val steps = ceil((segLen / maxSpacingPx).toDouble()).toInt().coerceIn(2, 16)
        for (s in 1..steps) {
          val t = s.toFloat() / steps
          val it = 1f - t
          val qx = it * it * prevX + 2f * it * t * cx + t * t * nx
          val qy = it * it * prevY + 2f * it * t * cy + t * t * ny
          val qp = it * prevP + t * np
          pushPt(qx, qy, qp)
        }
        prevX = nx; prevY = ny; prevP = np
      }
      val last = pts.last()
      val lx = last.offset.x * scale
      val ly = last.offset.y * scale
      val endDist = hypot(lx - prevX, ly - prevY)
      val endSteps = ceil((endDist / maxSpacingPx).toDouble()).toInt().coerceIn(1, 10)
      for (s in 1..endSteps) {
        val t = s.toFloat() / endSteps
        pushPt(prevX + (lx - prevX) * t, prevY + (ly - prevY) * t, prevP + (last.pressure - prevP) * t)
      }
    }

    if (rawX.size < 2) {
      return listOf(SamplePt(rawX[0], rawY[0], rawP[0], 0f, -1f, 0f))
    }

    val out = ArrayList<SamplePt>(rawX.size)
    var cumDist = 0f
    for (i in rawX.indices) {
      if (i > 0) {
        cumDist += hypot(rawX[i] - rawX[i - 1], rawY[i] - rawY[i - 1])
      }
      val tx: Float
      val ty: Float
      when (i) {
        0 -> {
          tx = rawX[1] - rawX[0]
          ty = rawY[1] - rawY[0]
        }
        rawX.lastIndex -> {
          tx = rawX[i] - rawX[i - 1]
          ty = rawY[i] - rawY[i - 1]
        }
        else -> {
          tx = rawX[i + 1] - rawX[i - 1]
          ty = rawY[i + 1] - rawY[i - 1]
        }
      }
      val len = hypot(tx, ty).coerceAtLeast(0.001f)
      val nx = -ty / len
      val ny = tx / len
      out.add(SamplePt(rawX[i], rawY[i], rawP[i], nx, ny, cumDist))
    }
    return out
  }

  private fun taperEnvelope(dist: Float, totalLen: Float, startPx: Float, endPx: Float): Float {
    val startF = if (startPx > 0.5f) smoothstep01(dist / startPx) else 1f
    val endF = if (endPx > 0.5f) smoothstep01((totalLen - dist) / endPx) else 1f
    return min(startF, endF)
  }

  private fun buildVariableWidthRibbon(
    samples: List<SamplePt>,
    totalLen: Float,
    startTaperPx: Float,
    endTaperPx: Float,
    baseWidth: Float,
    minWidthScale: Float,
    maxWidthScale: Float
  ): Path {
    val n = samples.size
    val leftX = FloatArray(n)
    val leftY = FloatArray(n)
    val rightX = FloatArray(n)
    val rightY = FloatArray(n)

    for (i in 0 until n) {
      val sp = samples[i]
      val env = taperEnvelope(sp.dist, totalLen, startTaperPx, endTaperPx)
      // Blend pressure & taper so flicks sharpen elegantly
      val widthFactor = (minWidthScale + (maxWidthScale - minWidthScale) * (0.28f + 0.72f * sp.pressure)) *
        (0.18f + 0.82f * env)
      val halfW = (baseWidth * widthFactor * 0.5f).coerceAtLeast(0.22f)
      leftX[i] = sp.x + sp.nx * halfW
      leftY[i] = sp.y + sp.ny * halfW
      rightX[i] = sp.x - sp.nx * halfW
      rightY[i] = sp.y - sp.ny * halfW
    }

    val path = Path()
    path.moveTo(leftX[0], leftY[0])
    for (i in 1 until n) {
      path.lineTo(leftX[i], leftY[i])
    }
    // Tapered tip point at end
    path.lineTo(samples[n - 1].x, samples[n - 1].y)
    for (i in n - 1 downTo 0) {
      path.lineTo(rightX[i], rightY[i])
    }
    // Tapered tip point at start
    path.lineTo(samples[0].x, samples[0].y)
    path.close()
    return path
  }

  private fun paperToothScale(canvasScale: Float, texture: PaperTextureType): Float {
    val base = when (texture) {
      PaperTextureType.SMOOTH -> 0.85f
      PaperTextureType.COLD_PRESS -> 0.92f
      PaperTextureType.ROUGH_CHARCOAL -> 1.05f
      PaperTextureType.VINTAGE_KRAFT -> 0.95f
      PaperTextureType.CANVAS_GRAIN -> 1.00f
      PaperTextureType.TONED_TAN, PaperTextureType.TONED_GRAY -> 0.94f
      PaperTextureType.DECKLE_COTTON -> 1.02f
      PaperTextureType.DOT_GRID, PaperTextureType.ISOMETRIC_GRID -> 0.86f
    }
    return (canvasScale * base).coerceIn(0.25f, 2.5f)
  }

  private fun makeToothedPaint(
    opaqueRgb: Int,
    alpha: Float,
    shader: BitmapShader,
    toothScale: Float,
    xfermode: PorterDuffXfermode?
  ): Paint {
    val matrix = threadLocalMatrix.get() ?: Matrix().also { threadLocalMatrix.set(it) }
    matrix.reset()
    matrix.setScale(toothScale, toothScale)
    shader.setLocalMatrix(matrix)
    return Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.FILL
      this.shader = shader
      colorFilter = PorterDuffColorFilter(opaqueRgb, PorterDuff.Mode.SRC_IN)
      this.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
      this.xfermode = xfermode
    }
  }

  private fun fillRibbon(
    canvas: Canvas,
    path: Path,
    opaqueRgb: Int,
    alpha: Float,
    shader: BitmapShader?,
    toothScale: Float,
    xfermode: PorterDuffXfermode?
  ) {
    if (alpha <= 0.004f) return
    val paint = if (shader != null) {
      makeToothedPaint(opaqueRgb, alpha, shader, toothScale, xfermode)
    } else {
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = opaqueRgb
        this.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        this.xfermode = xfermode
      }
    }
    canvas.drawPath(path, paint)
  }

  private fun drawToothedPathPass(
    canvas: Canvas,
    path: Path,
    strokeWidth: Float,
    alpha: Float,
    opaqueRgb: Int,
    paperTexture: PaperTextureType,
    toothScaleFactor: Float,
    useOpen: Boolean,
    xfermode: PorterDuffXfermode?
  ) {
    val shaders = getToothShaders(paperTexture)
    val shader = if (useOpen) shaders.openShader else shaders.richShader
    val paint = makeToothedPaint(opaqueRgb, alpha, shader, toothScaleFactor.coerceIn(0.4f, 1.8f), xfermode).apply {
      style = Paint.Style.STROKE
      this.strokeWidth = strokeWidth
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
    }
    canvas.drawPath(path, paint)
  }

  private fun buildSmoothPath(pts: List<StrokePoint>, scale: Float): Path {
    val path = Path()
    if (pts.size == 2) {
      path.moveTo(pts[0].offset.x * scale, pts[0].offset.y * scale)
      path.lineTo(pts[1].offset.x * scale, pts[1].offset.y * scale)
    } else {
      path.moveTo(pts[0].offset.x * scale, pts[0].offset.y * scale)
      for (i in 1 until pts.size - 1) {
        val p0 = pts[i].offset
        val p1 = pts[i + 1].offset
        val midX = (p0.x + p1.x) * 0.5f * scale
        val midY = (p0.y + p1.y) * 0.5f * scale
        path.quadTo(p0.x * scale, p0.y * scale, midX, midY)
      }
      path.lineTo(pts.last().offset.x * scale, pts.last().offset.y * scale)
    }
    return path
  }

  private fun drawSmoothUniformPath(
    canvas: Canvas,
    pts: List<StrokePoint>,
    scale: Float,
    strokeWidth: Float,
    alpha: Float,
    color: Int,
    cap: Paint.Cap,
    join: Paint.Join,
    xfermode: PorterDuffXfermode?
  ) {
    val path = buildSmoothPath(pts, scale)
    drawSmoothPathObj(canvas, path, strokeWidth, alpha, color, cap, join, xfermode)
  }

  private fun drawSmoothPathObj(
    canvas: Canvas,
    path: Path,
    strokeWidth: Float,
    alpha: Float,
    color: Int,
    cap: Paint.Cap,
    join: Paint.Join,
    xfermode: PorterDuffXfermode?
  ) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      this.strokeWidth = strokeWidth
      strokeCap = cap
      strokeJoin = join
      this.color = color
      this.alpha = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
      this.xfermode = xfermode
    }
    canvas.drawPath(path, paint)
  }

  private fun drawEraserStroke(
    canvas: Canvas,
    pts: List<StrokePoint>,
    scale: Float,
    baseWidth: Float,
    effectiveAlpha: Float,
    xfermode: PorterDuffXfermode?,
    eraseAsClear: Boolean,
    eraserColor: Int
  ) {
    val resolvedXfer = if (eraseAsClear) PorterDuffXfermode(PorterDuff.Mode.DST_OUT) else xfermode
    val resolvedColor = if (eraseAsClear) AndroidColor.WHITE else (eraserColor or 0xFF000000.toInt())
    if (pts.size == 1) {
      val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = resolvedColor
        alpha = (effectiveAlpha * 255f).toInt().coerceIn(0, 255)
        this.xfermode = resolvedXfer
      }
      canvas.drawCircle(pts[0].offset.x * scale, pts[0].offset.y * scale, baseWidth * 0.5f, paint)
    } else {
      drawSmoothUniformPath(canvas, pts, scale, baseWidth, effectiveAlpha, resolvedColor, Paint.Cap.ROUND, Paint.Join.ROUND, resolvedXfer)
    }
  }
}
