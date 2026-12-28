package com.example.model

import java.util.UUID

// =====================================================================
// A) COLOR PALETTES & HARMONIES
// =====================================================================

data class ColorPalette(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val colorsArgb: List<Int>,
  val isBuiltIn: Boolean = false
)

enum class HarmonyKind(val labelBn: String) {
  COMPLEMENTARY("পরিপূরক"),
  ANALOGOUS("পাশাপাশি"),
  TRIADIC("ত্রিভুজ"),
  TETRADIC("চতুর্ভুজ"),
  MONOCHROMATIC("একরঙা")
}

// =====================================================================
// B) FILE EXPORT & BATCH EXPORT
// =====================================================================

enum class PdfPageSizePreset(val labelBn: String) {
  IMAGE_FIT("ছবির মাপ"),
  A4("A4"),
  A5("A5")
}

enum class FileExportFormat(val labelBn: String, val extension: String, val mimeType: String) {
  PNG("PNG ছবি", "png", "image/png"),
  JPG("JPG ছবি", "jpg", "image/jpeg"),
  TRANSPARENT_PNG("স্বচ্ছ ব্যাকগ্রাউন্ড PNG", "png", "image/png"),
  PDF_SINGLE("একক PDF", "pdf", "application/pdf"),
  PDF_ALBUM("অ্যালবাম PDF", "pdf", "application/pdf"),
  PSD("PSD (লেয়ারসহ)", "psd", "image/vnd.adobe.photoshop")
}

enum class BatchExportFormat(val labelBn: String) {
  PNG("PNG"),
  JPG("JPG"),
  TRANSPARENT_PNG("স্বচ্ছ PNG"),
  PDF_ALBUM("PDF অ্যালবাম")
}

data class BatchExportFailure(
  val draftId: String,
  val draftTitle: String,
  val reasonBn: String
)

sealed class BatchExportStatus {
  data object Idle : BatchExportStatus()
  data class Running(
    val current: Int,
    val total: Int,
    val currentTitle: String,
    val fraction: Float
  ) : BatchExportStatus()

  data class Finished(
    val successCount: Int,
    val failedCount: Int,
    val failures: List<BatchExportFailure>,
    val outputFolderLabel: String,
    val primaryUriString: String? = null,
    val primaryMimeType: String = "application/pdf",
    val isCancelled: Boolean = false,
    val format: BatchExportFormat = BatchExportFormat.PNG
  ) : BatchExportStatus()
}

// =====================================================================
// C) GESTURES, UI CUSTOMIZATION & SETTINGS BACKUP
// =====================================================================

enum class DockPosition(val labelBn: String) {
  BOTTOM("নিচে"),
  LEFT("বামে"),
  RIGHT("ডানে")
}

data class GestureSettings(
  val twoFingerTapUndo: Boolean = true,
  val threeFingerTapRedo: Boolean = true,
  val longPressEyedropper: Boolean = true,
  val pinchZoom: Boolean = true,
  val twoFingerRotateView: Boolean = true,
  val twoFingerDoubleTapFit: Boolean = true,
  val palmRejection: Boolean = true
)

data class UiCustomizationSettings(
  val autoHideWhileDrawing: Boolean = true,
  val dockPosition: DockPosition = DockPosition.BOTTOM,
  val pinnedMoreTools: List<String> = emptyList()
) {
  companion object {
    const val MAX_PINNED_TOOLS = 6
  }
}

enum class BackupMergeMode(val labelBn: String) {
  MERGE("একত্র করুন (আগেরগুলো রেখে)"),
  REPLACE("প্রতিস্থাপন করুন")
}

data class BackupPreviewSummary(
  val appVersion: String,
  val backupDateLabel: String,
  val customBrushCount: Int,
  val paletteCount: Int,
  val favoriteGradientCount: Int,
  val recentColorCount: Int,
  val canvasPresetCount: Int,
  val hasStudioPreferences: Boolean,
  val hasGestureSettings: Boolean,
  val hasUiCustomization: Boolean
)
