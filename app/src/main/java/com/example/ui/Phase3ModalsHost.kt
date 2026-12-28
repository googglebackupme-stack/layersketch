package com.example.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DraftEntity
import com.example.data.DraftRepository
import com.example.data.DraftSnapshot
import com.example.model.CanvasSize
import com.example.model.ColorPalette
import com.example.model.FileExportFormat
import com.example.model.Layer
import com.example.model.LayerType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.launch

/**
 * Extracted modal host for Phase 3 single-file export menu (live canvas or saved draft)
 * and multi-page Album PDF builder so SketchbookAppScreen stays compact under the 64KB JVM limit.
 */
@Composable
fun Phase3ModalsHost(
  context: Context,
  draftRepository: DraftRepository,
  allDrafts: List<DraftEntity>,
  isExportMenuOpen: Boolean,
  exportMenuDraftTarget: DraftEntity?,
  liveTitle: String,
  liveLayers: List<Layer>,
  liveCanvasSize: CanvasSize,
  liveCanvasBgColor: Color,
  isAlbumPdfOpen: Boolean,
  onDismissExportMenu: () -> Unit,
  onOpenAlbumPdfFromMenu: () -> Unit,
  onDismissAlbumPdf: () -> Unit,
  onToastMessage: (String) -> Unit
) {
  val scope = rememberCoroutineScope()
  var isExporting by remember { mutableStateOf(false) }
  var lastResult by remember { mutableStateOf<SingleFileExportResult?>(null) }
  var loadedDraftSnapshot by remember { mutableStateOf<DraftSnapshot?>(null) }

  LaunchedEffect(isExportMenuOpen, exportMenuDraftTarget?.id) {
    if (isExportMenuOpen) {
      lastResult = null
      loadedDraftSnapshot = if (exportMenuDraftTarget != null) {
        draftRepository.loadDraft(exportMenuDraftTarget.id)
      } else {
        null
      }
    }
  }

  if (isExportMenuOpen) {
    val targetTitle = exportMenuDraftTarget?.title ?: liveTitle.ifBlank { "আঁকিবুঁকি" }
    ExportFormatMenuSheet(
      targetTitle = targetTitle,
      isExporting = isExporting,
      lastResult = lastResult,
      onSelectFormat = { format: FileExportFormat, pageSize, includeTitle ->
        if (isExporting) return@ExportFormatMenuSheet
        isExporting = true
        lastResult = null
        scope.launch {
          val snap = if (exportMenuDraftTarget != null) {
            loadedDraftSnapshot ?: draftRepository.loadDraft(exportMenuDraftTarget.id)
          } else null

          val layers = snap?.layers ?: liveLayers
          val w = (snap?.canvasSize ?: liveCanvasSize).width.toInt().coerceAtLeast(64)
          val h = (snap?.canvasSize ?: liveCanvasSize).height.toInt().coerceAtLeast(64)
          val bg = snap?.canvasBackgroundColor ?: liveCanvasBgColor
          val title = snap?.title ?: targetTitle

          val result = if (exportMenuDraftTarget != null && snap == null) {
            SingleFileExportResult(
              success = false,
              errorBn = "ড্রাফটটি পড়া যায়নি। আবার চেষ্টা করুন।"
            )
          } else {
            FileExportEngine.exportLayersToFormat(
              context = context,
              title = title,
              format = format,
              layers = layers,
              paperWidth = w,
              paperHeight = h,
              canvasColor = bg,
              pdfPageSize = pageSize,
              includePdfTitle = includeTitle
            )
          }
          isExporting = false
          lastResult = result
          if (result.success) {
            onToastMessage("সেভ হয়েছে: ${result.fileName}")
          } else {
            onToastMessage(result.errorBn ?: "রপ্তানি ব্যর্থ হয়েছে")
          }
        }
      },
      onOpenAlbumPdfBuilder = {
        onDismissExportMenu()
        onOpenAlbumPdfFromMenu()
      },
      onDismiss = {
        if (!isExporting) {
          onDismissExportMenu()
        }
      }
    )
  }

  if (isAlbumPdfOpen) {
    AlbumPdfBuilderDialog(
      allDrafts = allDrafts,
      initialSelectedIds = exportMenuDraftTarget?.id?.let { setOf(it) } ?: emptySet(),
      onStartAlbumExport = { orderedDrafts, albumTitle, pageSize, includeTitles ->
        onDismissAlbumPdf()
        if (orderedDrafts.isEmpty()) return@AlbumPdfBuilderDialog
        scope.launch {
          Toast.makeText(context, "অ্যালবাম PDF তৈরি হচ্ছে...", Toast.LENGTH_SHORT).show()
          val snapshots = orderedDrafts.mapNotNull { entity ->
            draftRepository.loadDraft(entity.id)
          }
          val result = FileExportEngine.exportAlbumPdf(
            context = context,
            albumTitle = albumTitle,
            snapshots = snapshots,
            pageSizePreset = pageSize,
            includeTitles = includeTitles
          )
          if (result.success && result.uri != null) {
            onToastMessage("অ্যালবাম PDF তৈরি হয়েছে: ${result.fileName}")
            FileExportEngine.shareExportedFile(
              context = context,
              uri = result.uri,
              mimeType = "application/pdf",
              title = result.fileName
            )
          } else {
            onToastMessage(result.errorBn ?: "অ্যালবাম PDF তৈরি ব্যর্থ হয়েছে")
          }
        }
      },
      onDismiss = onDismissAlbumPdf
    )
  }
}

/**
 * Compact floating Undo + Active Tool color/size pill shown when auto-hide hides the chrome while drawing.
 */
@Composable
fun AutoHideFloatingPill(
  isEraser: Boolean,
  brushColor: Color,
  brushSize: Float,
  onRestoreChrome: () -> Unit,
  onUndo: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(24.dp),
    color = AkibukiColors.LightSurface.copy(alpha = 0.92f),
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    shadowElevation = 3.dp,
    modifier = modifier.testTag("autohide_floating_pill")
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .clickable(onClick = onRestoreChrome)
        .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Undo,
        contentDescription = "পিছনে যান",
        tint = AkibukiColors.LightInk,
        modifier = Modifier
          .size(18.dp)
          .clickable(onClick = onUndo)
      )
      Box(
        modifier = Modifier
          .size(14.dp)
          .clip(CircleShape)
          .background(if (isEraser) Color(0xFFE5E7EB) else brushColor)
          .border(1.dp, AkibukiColors.LightBorder, CircleShape)
      )
      Text(
        text = "${toBanglaDigits(brushSize.toInt())}px",
        fontFamily = HindSiliguri,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
    }
  }
}

/**
 * Extracted host for ColorQuickSheet + image source collection (keeps SketchbookAppScreen bytecode lean).
 */
@Composable
fun Phase3ColorQuickSheetHost(
  layers: List<Layer>,
  canvasRevision: Long,
  currentColor: Color,
  recentColors: List<Color>,
  isEyedropperActive: Boolean,
  palettes: List<ColorPalette>,
  onSelectColor: (Color) -> Unit,
  onToggleEyedropper: () -> Unit,
  onOpenFullColorWheel: () -> Unit,
  onUpdatePalettes: (List<ColorPalette>) -> Unit,
  onDismiss: () -> Unit
) {
  val extractableSources = remember(layers.size, canvasRevision) {
    buildList {
      layers.filter { it.type == LayerType.IMAGE && it.imageBitmap != null }.forEach { imgLayer ->
        val bmp = try { imgLayer.imageBitmap?.asAndroidBitmap() } catch (_: Exception) { null }
        if (bmp != null) {
          val tag = if (imgLayer.isScannedLayer) "স্ক্যান: ${imgLayer.name}" else "ছবি: ${imgLayer.name}"
          add(ExtractableImageSource(id = imgLayer.id, labelBn = tag, bitmap = bmp))
        }
      }
    }
  }
  ColorQuickSheet(
    currentColor = currentColor,
    recentColors = recentColors,
    isEyedropperActive = isEyedropperActive,
    onSelectColor = onSelectColor,
    onToggleEyedropper = onToggleEyedropper,
    onOpenFullColorWheel = onOpenFullColorWheel,
    onDismiss = onDismiss,
    palettes = palettes,
    onUpdatePalettes = onUpdatePalettes,
    extractableSources = extractableSources
  )
}
