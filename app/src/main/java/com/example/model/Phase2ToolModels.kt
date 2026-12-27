package com.example.model

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import java.util.UUID

/**
 * Six calm, studio-grade color labels plus NONE for organizing layers & groups.
 */
enum class LayerLabelColor(
  val argbHex: Long?,
  val labelBn: String
) {
  NONE(null, "কোনো রঙ নয়"),
  FOREST(0xFF0E6B4F, "সবুজ"),
  AMBER(0xFFD97706, "কমলা"),
  CRIMSON(0xFFDC2626, "লাল"),
  INDIGO(0xFF3B5BDB, "নীল"),
  PLUM(0xFF7E22CE, "বেগুনি"),
  ESPRESSO(0xFF6B4F3B, "বাদামি");

  val composeColor: Color? get() = argbHex?.let { Color(it) }

  companion object {
    fun fromHex(hex: Long?): LayerLabelColor {
      if (hex == null) return NONE
      return entries.firstOrNull { it.argbHex == hex } ?: NONE
    }
  }
}

/**
 * Non-destructive layer / group adjustments.
 * All defaults produce an exact identity (no-op) so pre-Phase-2 layers stay untouched.
 */
data class LayerAdjustmentParams(
  val brightness: Float = 0f,         // -100f..100f
  val contrast: Float = 0f,           // -100f..100f
  val hueShiftDeg: Float = 0f,        // -180f..180f
  val saturation: Float = 0f,         // -100f..100f
  val grayscaleEnabled: Boolean = false,
  val grayscaleAmount: Float = 1f,    // 0f..1f (effective when grayscaleEnabled)
  val invert: Boolean = false,
  val blurRadius: Float = 0f,         // 0f..20f px
  val sharpenAmount: Float = 0f       // 0f..1f
) {
  val isIdentity: Boolean
    get() = kotlin.math.abs(brightness) < 0.01f &&
      kotlin.math.abs(contrast) < 0.01f &&
      kotlin.math.abs(hueShiftDeg) < 0.01f &&
      kotlin.math.abs(saturation) < 0.01f &&
      (!grayscaleEnabled || grayscaleAmount < 0.01f) &&
      !invert &&
      blurRadius < 0.05f &&
      sharpenAmount < 0.01f

  val hasColorFilter: Boolean
    get() = kotlin.math.abs(brightness) >= 0.01f ||
      kotlin.math.abs(contrast) >= 0.01f ||
      kotlin.math.abs(hueShiftDeg) >= 0.01f ||
      kotlin.math.abs(saturation) >= 0.01f ||
      (grayscaleEnabled && grayscaleAmount >= 0.01f) ||
      invert

  val hasSpatialFilter: Boolean
    get() = blurRadius >= 0.05f || sharpenAmount >= 0.01f

  fun lerpTo(target: LayerAdjustmentParams, tRaw: Float): LayerAdjustmentParams {
    val t = tRaw.coerceIn(0f, 1f)
    val startGray = if (grayscaleEnabled) grayscaleAmount else 0f
    val endGray = if (target.grayscaleEnabled) target.grayscaleAmount else 0f
    val gray = startGray + (endGray - startGray) * t
    return LayerAdjustmentParams(
      brightness = brightness + (target.brightness - brightness) * t,
      contrast = contrast + (target.contrast - contrast) * t,
      hueShiftDeg = hueShiftDeg + (target.hueShiftDeg - hueShiftDeg) * t,
      saturation = saturation + (target.saturation - saturation) * t,
      grayscaleEnabled = gray > 0.01f,
      grayscaleAmount = gray,
      invert = if (t >= 0.5f) target.invert else invert,
      blurRadius = blurRadius + (target.blurRadius - blurRadius) * t,
      sharpenAmount = sharpenAmount + (target.sharpenAmount - sharpenAmount) * t
    )
  }

  fun sanitize(): LayerAdjustmentParams = copy(
    brightness = brightness.coerceIn(-100f, 100f),
    contrast = contrast.coerceIn(-100f, 100f),
    hueShiftDeg = hueShiftDeg.coerceIn(-180f, 180f),
    saturation = saturation.coerceIn(-100f, 100f),
    grayscaleAmount = grayscaleAmount.coerceIn(0f, 1f),
    blurRadius = blurRadius.coerceIn(0f, 20f),
    sharpenAmount = sharpenAmount.coerceIn(0f, 1f)
  )
}

/**
 * Timestamped non-stroke timeline events captured during recording so video replay
 * reflects adjustments, group changes, pasted strokes, and scanned layer reveals smoothly.
 */
enum class TimelineLayerEventType {
  LAYER_ADJUSTMENT,
  GROUP_VISIBILITY,
  GROUP_OPACITY,
  GROUP_BLEND,
  SCAN_REVEAL,
  PASTE_REVEAL
}

data class TimelineLayerEvent(
  val id: String = UUID.randomUUID().toString(),
  val type: TimelineLayerEventType,
  val layerId: String,
  val timestampMs: Long,
  val durationMs: Long = 400L,
  val adjustment: LayerAdjustmentParams? = null,
  val previousAdjustment: LayerAdjustmentParams? = null,
  val visible: Boolean? = null,
  val opacity: Float? = null,
  val previousOpacity: Float? = null,
  val blendMode: LayerBlendMode? = null,
  val strokeIds: List<String> = emptyList()
)

/**
 * Deep-copyable session clipboard persisting across drafts during the app session.
 */
data class ClipboardPayload(
  val strokes: List<PencilStroke>,
  val sourceBounds: Rect,
  val sourceLayerName: String = "",
  val pasteCount: Int = 0
)

object SketchClipboard {
  @Volatile
  private var payload: ClipboardPayload? = null

  fun hasContent(): Boolean = payload != null && payload!!.strokes.isNotEmpty()

  fun peek(): ClipboardPayload? = payload

  fun copy(strokes: List<PencilStroke>, sourceBounds: Rect, sourceLayerName: String = "") {
    if (strokes.isEmpty()) return
    val deepCopied = strokes.map { s ->
      s.copy(
        points = s.points.toList(),
        fillOp = s.fillOp?.copy(
          clipPolygon = s.fillOp.clipPolygon.toList(),
          gradStops = s.fillOp.gradStops.toList()
        )
      )
    }
    payload = ClipboardPayload(
      strokes = deepCopied,
      sourceBounds = sourceBounds,
      sourceLayerName = sourceLayerName,
      pasteCount = 0
    )
  }

  /**
   * Produces fresh IDs offset slightly from the original (or previous paste)
   * so repeated pastes cascade nicely without overlapping identically.
   */
  fun instantiateForPaste(offsetStepPx: Float = 28f): List<PencilStroke>? {
    val current = payload ?: return null
    val nextCount = current.pasteCount + 1
    payload = current.copy(pasteCount = nextCount)
    val dx = offsetStepPx * nextCount
    val dy = offsetStepPx * nextCount
    val pasteGroupId = UUID.randomUUID().toString()
    val nowMs = System.currentTimeMillis()
    return current.strokes.map { orig ->
      val shiftedPts = orig.points.map { pt ->
        pt.copy(offset = Offset(pt.offset.x + dx, pt.offset.y + dy))
      }
      val shiftedFill = orig.fillOp?.let { fop ->
        val translatedMask = if (fop.maskPngBase64 != null && (dx != 0f || dy != 0f)) {
          transformFillMaskBase64(fop.maskPngBase64, fop.sourceWidth, fop.sourceHeight, fop.sourceWidth, fop.sourceHeight, dx, dy)
        } else {
          fop.maskPngBase64
        }
        fop.copy(
          tapX = fop.tapX + dx,
          tapY = fop.tapY + dy,
          gradStartX = fop.gradStartX + dx,
          gradStartY = fop.gradStartY + dy,
          gradEndX = fop.gradEndX + dx,
          gradEndY = fop.gradEndY + dy,
          clipPolygon = fop.clipPolygon.map { p -> Offset(p.x + dx, p.y + dy) },
          maskPngBase64 = translatedMask
        )
      }
      orig.copy(
        id = UUID.randomUUID().toString(),
        points = shiftedPts,
        fillOp = shiftedFill,
        startTimeMs = nowMs,
        pasteRevealGroupId = pasteGroupId,
        pasteTimestampMs = nowMs
      )
    }
  }

  internal fun transformFillMaskBase64(
    base64: String,
    srcW: Float,
    srcH: Float,
    dstW: Float,
    dstH: Float,
    dx: Float,
    dy: Float,
    scaleX: Float = 1f,
    scaleY: Float = 1f,
    rotationDeg: Float = 0f,
    pivotX: Float = srcW / 2f,
    pivotY: Float = srcH / 2f
  ): String? {
    return try {
      val bytes = android.util.Base64.decode(base64, android.util.Base64.NO_WRAP)
      val srcBmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return base64
      val outW = dstW.toInt().coerceIn(1, 2400)
      val outH = dstH.toInt().coerceIn(1, 2400)
      // Preserve actual mask scale ratio relative to source canvas
      val ratioX = srcBmp.width.toFloat() / srcW.coerceAtLeast(1f)
      val ratioY = srcBmp.height.toFloat() / srcH.coerceAtLeast(1f)
      val maskDstW = (dstW * ratioX).toInt().coerceIn(1, 2400)
      val maskDstH = (dstH * ratioY).toInt().coerceIn(1, 2400)
      val outBmp = android.graphics.Bitmap.createBitmap(maskDstW, maskDstH, android.graphics.Bitmap.Config.ARGB_8888)
      val c = android.graphics.Canvas(outBmp)
      val m = android.graphics.Matrix()
      m.postTranslate(-pivotX * ratioX, -pivotY * ratioY)
      m.postScale(scaleX, scaleY)
      if (kotlin.math.abs(rotationDeg) > 0.01f) m.postRotate(rotationDeg)
      m.postTranslate((pivotX + dx) * ratioX, (pivotY + dy) * ratioY)
      val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
      c.drawBitmap(srcBmp, m, paint)
      val baos = java.io.ByteArrayOutputStream()
      outBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, baos)
      srcBmp.recycle()
      outBmp.recycle()
      android.util.Base64.encodeToString(baos.toByteArray(), android.util.Base64.NO_WRAP)
    } catch (_: Exception) {
      base64
    }
  }

  fun clear() {
    payload = null
  }
}

/**
 * Aspect ratio presets for the Canvas Crop tool.
 */
enum class CropAspectRatioPreset(
  val labelBn: String,
  val ratio: Float? // width / height; null = freeform
) {
  FREE("মুক্ত", null),
  REELS_9_16("9:16 Reels", 9f / 16f),
  YOUTUBE_16_9("16:9 YouTube", 16f / 9f),
  POST_4_5("4:5 পোস্ট", 4f / 5f),
  SQUARE_1_1("1:1", 1f),
  A4("A4", 210f / 297f),
  A5("A5", 148f / 210f)
}

/**
 * 9-point anchor grid used when resizing canvas area only.
 */
enum class CropAnchor(
  val xFraction: Float, // 0 = left, 0.5 = center, 1 = right
  val yFraction: Float, // 0 = top, 0.5 = center, 1 = bottom
  val labelBn: String
) {
  TOP_LEFT(0f, 0f, "উপরে-বামে"),
  TOP_CENTER(0.5f, 0f, "উপরে-মাঝে"),
  TOP_RIGHT(1f, 0f, "উপরে-ডানে"),
  CENTER_LEFT(0f, 0.5f, "মাঝে-বামে"),
  CENTER(0.5f, 0.5f, "কেন্দ্র"),
  CENTER_RIGHT(1f, 0.5f, "মাঝে-ডানে"),
  BOTTOM_LEFT(0f, 1f, "নিচে-বামে"),
  BOTTOM_CENTER(0.5f, 1f, "নিচে-মাঝে"),
  BOTTOM_RIGHT(1f, 1f, "নিচে-ডানে")
}

/**
 * Resize behavior modes.
 */
enum class ResizeMode(val labelBn: String, val descBn: String) {
  SCALE_ARTWORK("ছবি বড়/ছোট হবে", "ভেক্টর স্ট্রোক শার্প রেখে পুরো ছবি নতুন সাইজে ফিট হবে"),
  CANVAS_ONLY("শুধু জায়গা বাড়বে/কমবে", "আঁকার আসল মাপ অপরিবর্তিত থাকবে, শুধু ক্যানভাসের সীমা বদলাবে")
}

/**
 * Output cleanup modes for the offline paper sketch scanner.
 */
enum class ScanOutputMode(val labelBn: String, val descBn: String) {
  LINE_ART("লাইন আর্ট", "স্বচ্ছ ব্যাকগ্রাউন্ড ও অ্যান্টি-অ্যালিয়াসড রেখা (ক্যালিগ্রাফি/শেডিং ধরে রাখে)"),
  PHOTO("ছবি হিসেবে", "পরিষ্কার করা সাদা কাগজসহ পূর্ণাঙ্গ ছবি লেয়ার")
}

/**
 * How a scanned paper image is added to the layer stack.
 */
enum class ScanImportRole(val labelBn: String, val descBn: String) {
  ARTWORK_LAYER("আঁকার লেয়ার", "এক্সপোর্ট ও ভিডিওতে স্বাভাবিকভাবে যুক্ত হবে"),
  TRACING_REFERENCE("ট্রেসিং রেফারেন্স", "হালকা করে দেখাবে; ডিফল্টভাবে এক্সপোর্ট ও ভিডিওতে যাবে না")
}

data class ScanCleanupParams(
  val whiteBalance: Float = 0.72f,     // 0..1 paper whitening
  val shadowRemoval: Float = 0.78f,    // 0..1 illumination / stain leveling
  val lineDarkness: Float = 0.60f,     // 0..1 contrast & stroke darkening
  val mode: ScanOutputMode = ScanOutputMode.LINE_ART
)

/**
 * Full-canvas snapshot used by UndoActionItem for single-step undo of
 * group merge, group delete, layer adjustment apply, crop, and resize.
 */
data class CanvasStateSnapshot(
  val layers: List<Layer>,
  val activeLayerId: String,
  val recordedStrokes: List<PencilStroke>,
  val timelineEvents: List<TimelineLayerEvent>,
  val canvasSize: CanvasSize,
  val guideState: PrecisionGuideState
)
