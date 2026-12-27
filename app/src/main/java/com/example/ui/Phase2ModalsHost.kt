package com.example.ui

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.DraftSerializer
import com.example.model.CanvasSize
import com.example.model.CanvasStateSnapshot
import com.example.model.CropAnchor
import com.example.model.Layer
import com.example.model.LayerAdjustmentParams
import com.example.model.LayerType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.PrecisionGuideState
import com.example.model.ResizeMode
import com.example.model.ScanImportRole
import com.example.model.TimelineLayerEvent
import com.example.model.TimelineLayerEventType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Isolated composable host for all Phase 2 modal sheets/dialogs:
 * - Non-destructive Layer / Group Adjustment sheet
 * - Full-screen Canvas Crop dialog
 * - Canvas Resize sheet
 * - 100% offline Sketch Scanner dialog
 * - Processing overlay while crop/resize runs on Dispatchers.Default
 *
 * Extracted out of SketchbookAppScreen to keep bytecode size well under JVM's 64KB method limit.
 */
@Composable
fun Phase2ModalsHost(
  layers: List<Layer>,
  canvasSize: CanvasSize,
  canvasBackgroundColor: Color,
  paperTexture: PaperTextureType,
  canvasRevision: Long,
  guideState: PrecisionGuideState,
  recordedStrokes: List<PencilStroke>,
  timelineEvents: List<TimelineLayerEvent>,
  isLiveRecording: Boolean,
  adjustmentTargetLayerId: String?,
  showCanvasCropDialog: Boolean,
  showCanvasResizeSheet: Boolean,
  showSketchScanDialog: Boolean,
  isApplyingCanvasOp: Boolean,
  coroutineScope: CoroutineScope,
  captureFullSnapshot: () -> CanvasStateSnapshot,
  onApplyLayerAdjustment: (targetId: String, newParams: LayerAdjustmentParams, prevParams: LayerAdjustmentParams, before: CanvasStateSnapshot) -> Unit,
  onDismissLayerAdjustment: () -> Unit,
  onSetApplyingCanvasOp: (Boolean) -> Unit,
  onApplyCanvasTransformResult: (result: CanvasTransformResult, before: CanvasStateSnapshot, labelBn: String, toastBn: String) -> Unit,
  onDismissCanvasCrop: () -> Unit,
  onDismissCanvasResize: () -> Unit,
  onImportScannedLayer: (bitmap: Bitmap, layerName: String, role: ScanImportRole, before: CanvasStateSnapshot) -> Unit,
  onDismissSketchScanner: () -> Unit
) {
  val context = LocalContext.current

  // 1) Live-Preview Non-Destructive Layer / Group Adjustment Sheet
  adjustmentTargetLayerId?.let { targetId ->
    val targetLayer = layers.find { it.id == targetId }
    if (targetLayer == null) {
      onDismissLayerAdjustment()
    } else {
      val previewBmp = remember(targetId, canvasRevision) {
        try {
          val renderLayers = if (targetLayer.isGroup) {
            val children = layers.filter { it.parentGroupId == targetLayer.id }
            children + listOfNotNull(layers.find { it.type == LayerType.BACKGROUND }?.copy(backgroundColor = Color.Transparent))
          } else {
            listOf(targetLayer)
          }
          DraftSerializer.renderCompositeBitmap(
            layers = renderLayers.map { it.copy(adjustment = LayerAdjustmentParams()) },
            paperWidth = canvasSize.width,
            paperHeight = canvasSize.height,
            canvasBackgroundColor = Color.Transparent,
            paperTexture = PaperTextureType.SMOOTH,
            maxDimension = 420
          )
        } catch (_: Exception) {
          null
        }
      }
      LayerAdjustmentSheet(
        layerName = targetLayer.name,
        isGroup = targetLayer.isGroup,
        initialParams = targetLayer.adjustment,
        previewSourceBitmap = previewBmp,
        onApply = { newParams ->
          val before = captureFullSnapshot()
          val prevParams = targetLayer.adjustment
          onApplyLayerAdjustment(targetId, newParams, prevParams, before)
          Toast.makeText(context, "'${targetLayer.name}' সাজানো হয়েছে", Toast.LENGTH_SHORT).show()
          onDismissLayerAdjustment()
        },
        onDismiss = onDismissLayerAdjustment
      )
    }
  }

  // 2) Full-screen Canvas Crop Dialog
  if (showCanvasCropDialog) {
    val cropPreviewBmp = remember(canvasRevision, canvasSize) {
      try {
        DraftSerializer.renderCompositeBitmap(
          layers = layers,
          paperWidth = canvasSize.width,
          paperHeight = canvasSize.height,
          canvasBackgroundColor = canvasBackgroundColor,
          paperTexture = paperTexture,
          maxDimension = 720
        )
      } catch (_: Exception) {
        null
      }
    }
    CanvasCropDialog(
      previewBitmap = cropPreviewBmp,
      canvasSize = canvasSize,
      hasRecording = recordedStrokes.isNotEmpty() || timelineEvents.isNotEmpty(),
      onApplyCrop = { cropRect, straightenDeg, outW, outH ->
        val before = captureFullSnapshot()
        val layersCopy = LayerGroupOps.deepCopyLayers(layers)
        val recCopy = recordedStrokes.toList()
        val evCopy = timelineEvents.toList()
        val oldSizeCopy = canvasSize.copy()
        val guideCopy = guideState.copy()
        coroutineScope.launch {
          onSetApplyingCanvasOp(true)
          val result = withContext(Dispatchers.Default) {
            CanvasCropResizeEngine.applyCrop(
              layers = layersCopy,
              recordedStrokes = recCopy,
              timelineEvents = evCopy,
              oldSize = oldSizeCopy,
              guideState = guideCopy,
              cropRect = cropRect,
              straightenDeg = straightenDeg,
              outputWidth = outW,
              outputHeight = outH
            )
          }
          onApplyCanvasTransformResult(
            result,
            before,
            "ক্যানভাস কাটা",
            "ক্যানভাস কাটা হয়েছে: ${toBanglaDigits(outW)}×${toBanglaDigits(outH)}"
          )
          onSetApplyingCanvasOp(false)
        }
      },
      onDismiss = onDismissCanvasCrop
    )
  }

  // 3) Canvas Resize Sheet
  if (showCanvasResizeSheet) {
    CanvasResizeSheet(
      currentCanvasSize = canvasSize,
      layers = layers,
      onApplyResize = { newW: Int, newH: Int, mode: ResizeMode, anchor: CropAnchor ->
        val before = captureFullSnapshot()
        val layersCopy = LayerGroupOps.deepCopyLayers(layers)
        val recCopy = recordedStrokes.toList()
        val evCopy = timelineEvents.toList()
        val oldSizeCopy = canvasSize.copy()
        val guideCopy = guideState.copy()
        coroutineScope.launch {
          onSetApplyingCanvasOp(true)
          val result = withContext(Dispatchers.Default) {
            CanvasCropResizeEngine.applyResize(
              layers = layersCopy,
              recordedStrokes = recCopy,
              timelineEvents = evCopy,
              oldSize = oldSizeCopy,
              guideState = guideCopy,
              newWidth = newW,
              newHeight = newH,
              mode = mode,
              anchor = anchor
            )
          }
          onApplyCanvasTransformResult(
            result,
            before,
            "ক্যানভাস রিসাইজ",
            "ক্যানভাসের নতুন সাইজ: ${toBanglaDigits(newW)}×${toBanglaDigits(newH)}"
          )
          onSetApplyingCanvasOp(false)
        }
      },
      onDismiss = onDismissCanvasResize
    )
  }

  // 4) 100% Offline Sketch Scanner Dialog (works from both HomeScreen & Drawing Screen)
  if (showSketchScanDialog) {
    SketchScanDialog(
      maxCanvasDimPx = maxOf(canvasSize.width.toInt(), canvasSize.height.toInt()).coerceIn(1080, 2400),
      onImportScannedLayer = { scannedBmp, layerName, role ->
        val before = captureFullSnapshot()
        onImportScannedLayer(scannedBmp, layerName, role, before)
        onDismissSketchScanner()
      },
      onDismiss = onDismissSketchScanner
    )
  }

  // 5) Busy overlay while crop/resize transforms layers & fill masks
  if (isApplyingCanvasOp) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = 0.45f))
        .zIndex(99f),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = AkibukiColors.LightSurface,
        shadowElevation = 6.dp
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            color = AkibukiColors.LightPrimary,
            strokeWidth = 2.5.dp
          )
          Text(
            "ক্যানভাস সাজানো হচ্ছে...",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightInk
          )
        }
      }
    }
  }
}
