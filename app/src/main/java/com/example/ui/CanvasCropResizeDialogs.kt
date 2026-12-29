package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.CanvasPresets
import com.example.model.CanvasSize
import com.example.model.CropAnchor
import com.example.model.CropAspectRatioPreset
import com.example.model.Layer
import com.example.model.ResizeMode
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class CropDragTarget {
  NONE, MOVE, TL, TR, BL, BR, TOP, BOTTOM, LEFT, RIGHT
}

/**
 * Full-screen interactive Canvas Crop Dialog with draggable corner/edge handles,
 * rule-of-thirds overlay, aspect ratio presets, straighten slider (-15..15°),
 * and live resulting pixel size in Bangla digits.
 */
@Composable
fun CanvasCropDialog(
  previewBitmap: Bitmap?,
  canvasSize: CanvasSize,
  hasRecording: Boolean,
  onApplyCrop: (cropRect: Rect, straightenDeg: Float, outW: Int, outH: Int) -> Unit,
  onDismiss: () -> Unit
) {
  val cw = canvasSize.width.coerceAtLeast(200f)
  val ch = canvasSize.height.coerceAtLeast(200f)

  // Normalized crop rectangle in 0..1 canvas space
  var leftN by remember { mutableFloatStateOf(0.06f) }
  var topN by remember { mutableFloatStateOf(0.06f) }
  var rightN by remember { mutableFloatStateOf(0.94f) }
  var bottomN by remember { mutableFloatStateOf(0.94f) }
  var selectedPreset by remember { mutableStateOf(CropAspectRatioPreset.FREE) }
  var straightenDeg by remember { mutableFloatStateOf(0f) }
  var dragTarget by remember { mutableStateOf(CropDragTarget.NONE) }
  var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
  var showRecordingConfirm by remember { mutableStateOf(false) }

  val outW = ((rightN - leftN) * cw).roundToInt().coerceAtLeast(CanvasCropResizeEngine.MIN_CANVAS_PX)
  val outH = ((bottomN - topN) * ch).roundToInt().coerceAtLeast(CanvasCropResizeEngine.MIN_CANVAS_PX)
  val cropRectCanvas = Rect(leftN * cw, topN * ch, rightN * cw, bottomN * ch)

  fun applyAspectPreset(preset: CropAspectRatioPreset) {
    selectedPreset = preset
    val targetRatio = preset.ratio ?: return
    val currentRatio = cw / ch
    if (targetRatio > currentRatio) {
      // Wider than canvas: full width, centered height
      val wN = 0.96f
      val hN = ((wN * cw) / targetRatio / ch).coerceIn(0.18f, 0.96f)
      leftN = (1f - wN) / 2f
      rightN = leftN + wN
      topN = (1f - hN) / 2f
      bottomN = topN + hN
    } else {
      // Taller than canvas: full height, centered width
      val hN = 0.96f
      val wN = ((hN * ch) * targetRatio / cw).coerceIn(0.18f, 0.96f)
      topN = (1f - hN) / 2f
      bottomN = topN + hN
      leftN = (1f - wN) / 2f
      rightN = leftN + wN
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF141816))
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Crop, contentDescription = null, tint = Color(0xFF2FA37C))
          Column {
            Text(
              text = "ক্যানভাস কাটুন",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
            Text(
              text = "${toBanglaDigits(outW)} × ${toBanglaDigits(outH)} পিক্সেল",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = Color(0xFFB7C4BD)
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = Color.White)
        }
      }

      // Interactive Crop Stage
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .clip(AkibukiRadii.Card)
          .background(Color(0xFF0E1110))
          .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center
      ) {
        val availW = boxSize.width.toFloat().coerceAtLeast(1f)
        val availH = boxSize.height.toFloat().coerceAtLeast(1f)
        val fitScale = minOf(availW * 0.90f / cw, availH * 0.90f / ch)
        val drawW = cw * fitScale
        val drawH = ch * fitScale
        val originX = (availW - drawW) / 2f
        val originY = (availH - drawH) / 2f

        Box(
          modifier = Modifier
            .fillMaxSize()
            .pointerInput(drawW, drawH, selectedPreset) {
              val minFracX = (CanvasCropResizeEngine.MIN_CANVAS_PX / cw).coerceIn(0.12f, 0.85f)
              val minFracY = (CanvasCropResizeEngine.MIN_CANVAS_PX / ch).coerceIn(0.12f, 0.85f)
              detectDragGestures(
                onDragStart = { pos ->
                  val lx = originX + leftN * drawW
                  val rx = originX + rightN * drawW
                  val ty = originY + topN * drawH
                  val by = originY + bottomN * drawH
                  val tol = 64f // Generous >=48dp touch tolerance around every corner/edge
                  dragTarget = when {
                    hypot(pos.x - lx, pos.y - ty) <= tol -> CropDragTarget.TL
                    hypot(pos.x - rx, pos.y - ty) <= tol -> CropDragTarget.TR
                    hypot(pos.x - lx, pos.y - by) <= tol -> CropDragTarget.BL
                    hypot(pos.x - rx, pos.y - by) <= tol -> CropDragTarget.BR
                    kotlin.math.abs(pos.y - ty) <= tol * 0.7f && pos.x in lx..rx -> CropDragTarget.TOP
                    kotlin.math.abs(pos.y - by) <= tol * 0.7f && pos.x in lx..rx -> CropDragTarget.BOTTOM
                    kotlin.math.abs(pos.x - lx) <= tol * 0.7f && pos.y in ty..by -> CropDragTarget.LEFT
                    kotlin.math.abs(pos.x - rx) <= tol * 0.7f && pos.y in ty..by -> CropDragTarget.RIGHT
                    pos.x in lx..rx && pos.y in ty..by -> CropDragTarget.MOVE
                    else -> CropDragTarget.NONE
                  }
                },
                onDragEnd = { dragTarget = CropDragTarget.NONE },
                onDragCancel = { dragTarget = CropDragTarget.NONE },
                onDrag = { change, dragAmount ->
                  change.consume()
                  val dxN = dragAmount.x / drawW.coerceAtLeast(1f)
                  val dyN = dragAmount.y / drawH.coerceAtLeast(1f)
                  val ratio = selectedPreset.ratio
                  when (dragTarget) {
                    CropDragTarget.MOVE -> {
                      val w = rightN - leftN
                      val h = bottomN - topN
                      val nl = (leftN + dxN).coerceIn(0f, 1f - w)
                      val nt = (topN + dyN).coerceIn(0f, 1f - h)
                      leftN = nl; rightN = nl + w
                      topN = nt; bottomN = nt + h
                    }
                    CropDragTarget.TL -> {
                      leftN = (leftN + dxN).coerceIn(0f, rightN - minFracX)
                      topN = (topN + dyN).coerceIn(0f, bottomN - minFracY)
                      if (ratio != null) {
                        val h = ((rightN - leftN) * cw / ratio / ch).coerceIn(minFracY, bottomN)
                        topN = (bottomN - h).coerceIn(0f, bottomN - minFracY)
                      }
                    }
                    CropDragTarget.TR -> {
                      rightN = (rightN + dxN).coerceIn(leftN + minFracX, 1f)
                      topN = (topN + dyN).coerceIn(0f, bottomN - minFracY)
                      if (ratio != null) {
                        val h = ((rightN - leftN) * cw / ratio / ch).coerceIn(minFracY, bottomN)
                        topN = (bottomN - h).coerceIn(0f, bottomN - minFracY)
                      }
                    }
                    CropDragTarget.BL -> {
                      leftN = (leftN + dxN).coerceIn(0f, rightN - minFracX)
                      bottomN = (bottomN + dyN).coerceIn(topN + minFracY, 1f)
                      if (ratio != null) {
                        val h = ((rightN - leftN) * cw / ratio / ch).coerceIn(minFracY, 1f - topN)
                        bottomN = (topN + h).coerceIn(topN + minFracY, 1f)
                      }
                    }
                    CropDragTarget.BR -> {
                      rightN = (rightN + dxN).coerceIn(leftN + minFracX, 1f)
                      bottomN = (bottomN + dyN).coerceIn(topN + minFracY, 1f)
                      if (ratio != null) {
                        val h = ((rightN - leftN) * cw / ratio / ch).coerceIn(minFracY, 1f - topN)
                        bottomN = (topN + h).coerceIn(topN + minFracY, 1f)
                      }
                    }
                    CropDragTarget.TOP -> {
                      if (ratio == null) topN = (topN + dyN).coerceIn(0f, bottomN - minFracY)
                    }
                    CropDragTarget.BOTTOM -> {
                      if (ratio == null) bottomN = (bottomN + dyN).coerceIn(topN + minFracY, 1f)
                    }
                    CropDragTarget.LEFT -> {
                      if (ratio == null) leftN = (leftN + dxN).coerceIn(0f, rightN - minFracX)
                    }
                    CropDragTarget.RIGHT -> {
                      if (ratio == null) rightN = (rightN + dxN).coerceIn(leftN + minFracX, 1f)
                    }
                    CropDragTarget.NONE -> {}
                  }
                }
              )
            }
        ) {
          // Artwork preview underneath with straighten rotation
          if (previewBitmap != null && !previewBitmap.isRecycled) {
            Image(
              bitmap = previewBitmap.asImageBitmap(),
              contentDescription = "ক্যানভাস প্রিভিউ",
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
                .graphicsLayer { rotationZ = straightenDeg }
            )
          }

          // Crop mask, rule-of-thirds grid, and handles
          Canvas(modifier = Modifier.fillMaxSize()) {
            val lx = originX + leftN * drawW
            val rx = originX + rightN * drawW
            val ty = originY + topN * drawH
            val by = originY + bottomN * drawH
            val cwBox = rx - lx
            val chBox = by - ty

            val dim = Color.Black.copy(alpha = 0.58f)
            // Outer darkened bands
            drawRect(dim, Offset(0f, 0f), Size(size.width, ty))
            drawRect(dim, Offset(0f, by), Size(size.width, (size.height - by).coerceAtLeast(0f)))
            drawRect(dim, Offset(0f, ty), Size(lx, chBox))
            drawRect(dim, Offset(rx, ty), Size((size.width - rx).coerceAtLeast(0f), chBox))

            // Rule of thirds lines
            val gridColor = Color.White.copy(alpha = 0.45f)
            for (k in 1..2) {
              val gx = lx + cwBox * (k / 3f)
              val gy = ty + chBox * (k / 3f)
              drawLine(gridColor, Offset(gx, ty), Offset(gx, by), strokeWidth = 1.5f)
              drawLine(gridColor, Offset(lx, gy), Offset(rx, gy), strokeWidth = 1.5f)
            }

            // Crisp border
            drawRect(
              color = Color(0xFF2FA37C),
              topLeft = Offset(lx, ty),
              size = Size(cwBox, chBox),
              style = Stroke(width = 3.5f)
            )

            // Corner & edge visual handles
            val corners = listOf(Offset(lx, ty), Offset(rx, ty), Offset(lx, by), Offset(rx, by))
            corners.forEach { c ->
              drawCircle(Color.White, radius = 14f, center = c)
              drawCircle(Color(0xFF0E6B4F), radius = 9f, center = c)
            }
            val edges = listOf(
              Offset((lx + rx) / 2f, ty),
              Offset((lx + rx) / 2f, by),
              Offset(lx, (ty + by) / 2f),
              Offset(rx, (ty + by) / 2f)
            )
            edges.forEach { e ->
              drawCircle(Color.White, radius = 9f, center = e)
            }
          }
        }
      }

      // Aspect ratio preset chips
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        CropAspectRatioPreset.entries.forEach { preset ->
          val active = preset == selectedPreset
          Surface(
            onClick = { applyAspectPreset(preset) },
            shape = RoundedCornerShape(14.dp),
            color = if (active) AkibukiColors.LightPrimary else Color(0xFF232926),
            border = BorderStroke(1.dp, if (active) Color(0xFF2FA37C) else Color(0xFF39423E)),
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
              Text(
                text = preset.labelBn,
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
              )
            }
          }
        }
      }

      // Straighten slider (-15°..15°)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Card)
          .background(Color(0xFF1E2421))
          .padding(horizontal = 14.dp, vertical = 8.dp)
      ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("সোজা করুন (রোটেট)", fontFamily = HindSiliguri, fontSize = 12.sp, color = Color.White)
          Text(
            "${toBanglaDigits(straightenDeg.roundToInt())}°",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF2FA37C)
          )
        }
        Slider(
          value = straightenDeg,
          onValueChange = { straightenDeg = it },
          valueRange = -15f..15f,
          colors = SliderDefaults.colors(
            thumbColor = Color(0xFF2FA37C),
            activeTrackColor = Color(0xFF2FA37C),
            inactiveTrackColor = Color(0xFF363F3B)
          )
        )
      }

      // Cancel / Apply
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = onDismiss,
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, Color(0xFF444F4A)),
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("crop_cancel_btn")
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 14.sp, color = Color.White)
        }
        Button(
          onClick = {
            if (hasRecording) {
              showRecordingConfirm = true
            } else {
              onApplyCrop(cropRectCanvas, straightenDeg, outW, outH)
              onDismiss()
            }
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("crop_apply_btn")
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("কাটা প্রয়োগ করুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }

  // Recording-exists safety confirmation dialog (never silently corrupt a recording)
  if (showRecordingConfirm) {
    AlertDialog(
      onDismissRequest = { showRecordingConfirm = false },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          "রেকর্ডিংও কাটবেন?",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          "এই ড্রাফটে ইতিমধ্যে ভিডিও রেকর্ডিং আছে। ক্যানভাস কাটলে রেকর্ডিংয়ের সব স্ট্রোক ও গাইডও নতুন সাইজে কাটতে হবে।",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showRecordingConfirm = false
            onApplyCrop(cropRectCanvas, straightenDeg, outW, outH)
            onDismiss()
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("রেকর্ডিংসহ কাটুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { showRecordingConfirm = false },
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("বাতিল করুন", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }
}

/**
 * Canvas Resize Sheet supporting presets + custom W/H, 9-point anchor grid,
 * mode toggle ("ছবি বড়/ছোট হবে" vs "শুধু জায়গা বাড়বে/কমবে"), validation (200..6000),
 * and downscale Bangla warning for raster content.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasResizeSheet(
  currentCanvasSize: CanvasSize,
  layers: List<Layer>,
  onApplyResize: (newW: Int, newH: Int, mode: ResizeMode, anchor: CropAnchor) -> Unit,
  onDismiss: () -> Unit
) {
  var widthText by remember { mutableStateOf(currentCanvasSize.width.roundToInt().toString()) }
  var heightText by remember { mutableStateOf(currentCanvasSize.height.roundToInt().toString()) }
  var selectedMode by remember { mutableStateOf(ResizeMode.SCALE_ARTWORK) }
  var selectedAnchor by remember { mutableStateOf(CropAnchor.CENTER) }
  var validationError by remember { mutableStateOf<String?>(null) }

  val parsedW = widthText.toIntOrNull() ?: 0
  val parsedH = heightText.toIntOrNull() ?: 0
  val showDownscaleWarning = remember(parsedW, parsedH, selectedMode, layers, currentCanvasSize) {
    parsedW >= CanvasCropResizeEngine.MIN_CANVAS_PX &&
      parsedH >= CanvasCropResizeEngine.MIN_CANVAS_PX &&
      CanvasCropResizeEngine.willDownscaleRasterContent(layers, currentCanvasSize, parsedW, parsedH, selectedMode)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.AspectRatio, contentDescription = null, tint = AkibukiColors.LightPrimary)
          Text(
            "ক্যানভাসের সাইজ বদলান",
            fontFamily = HindSiliguri,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
        }
      }

      // Quick Presets
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        CanvasPresets.ALL.forEach { preset ->
          Surface(
            onClick = {
              widthText = preset.width.roundToInt().toString()
              heightText = preset.height.roundToInt().toString()
              validationError = null
            },
            shape = RoundedCornerShape(12.dp),
            color = AkibukiColors.LightSurface,
            border = BorderStroke(1.dp, AkibukiColors.LightBorder),
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
              Text(preset.name, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
            }
          }
        }
      }

      // Custom Width / Height Inputs
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = widthText,
          onValueChange = {
            widthText = it.filter(Char::isDigit)
            validationError = null
          },
          label = { Text("প্রস্থ (px)", fontFamily = HindSiliguri, fontSize = 12.sp) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = AkibukiRadii.Chip,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary
          ),
          modifier = Modifier.weight(1f).testTag("resize_width_input")
        )
        OutlinedTextField(
          value = heightText,
          onValueChange = {
            heightText = it.filter(Char::isDigit)
            validationError = null
          },
          label = { Text("উচ্চতা (px)", fontFamily = HindSiliguri, fontSize = 12.sp) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          shape = AkibukiRadii.Chip,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary
          ),
          modifier = Modifier.weight(1f).testTag("resize_height_input")
        )
      }

      validationError?.let { err ->
        Text(
          text = err,
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = AkibukiColors.RecordRed
        )
      }

      // Resize Mode Selection
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("কীভাবে বদলাবে?", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
        ResizeMode.entries.forEach { mode ->
          val active = mode == selectedMode
          Surface(
            onClick = { selectedMode = mode },
            shape = AkibukiRadii.Card,
            color = if (active) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
            border = BorderStroke(if (active) 2.dp else 1.dp, if (active) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                mode.labelBn,
                fontFamily = HindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) AkibukiColors.LightPrimary else AkibukiColors.LightInk
              )
              Text(mode.descBn, fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
            }
          }
        }
      }

      // 9-point Anchor Grid when CANVAS_ONLY is selected
      if (selectedMode == ResizeMode.CANVAS_ONLY) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
          Text("আগের আঁকা কোথায় থাকবে?", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
          val rows = CropAnchor.entries.chunked(3)
          rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              row.forEach { anchor ->
                val active = anchor == selectedAnchor
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .clip(AkibukiRadii.Chip)
                    .background(if (active) AkibukiColors.LightPrimary else AkibukiColors.LightSurface)
                    .border(1.dp, if (active) AkibukiColors.LightPrimary else AkibukiColors.LightBorder, AkibukiRadii.Chip)
                    .clickable { selectedAnchor = anchor },
                  contentAlignment = Alignment.Center
                ) {
                  Box(
                    modifier = Modifier
                      .size(if (active) 14.dp else 9.dp)
                      .clip(CircleShape)
                      .background(if (active) Color.White else AkibukiColors.LightSecondary)
                  )
                }
              }
            }
          }
          Text(selectedAnchor.labelBn, fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
        }
      }

      // Downscale warning for raster content
      if (showDownscaleWarning) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(AkibukiRadii.Chip)
            .background(AkibukiColors.LightAmberContainer)
            .border(1.dp, AkibukiColors.LightAmber, AkibukiRadii.Chip)
            .padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.Warning, contentDescription = null, tint = AkibukiColors.LightAmber, modifier = Modifier.size(20.dp))
          Text(
            "সাইজ ছোট করলে স্ক্যান/ভরাট রঙের রাস্টার অংশ সামান্য নরম হতে পারে। ভেক্টর স্ট্রোক শার্পই থাকবে।",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.LightInk
          )
        }
      }

      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightBackground)
          .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onDismiss,
          shape = AkibukiRadii.Button,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
        Button(
          onClick = {
            when (val check = CanvasCropResizeEngine.validateDimensions(parsedW, parsedH)) {
              is CanvasDimensionValidation.Invalid -> validationError = check.messageBn
              is CanvasDimensionValidation.Valid -> {
                onApplyResize(check.width, check.height, selectedMode, selectedAnchor)
                onDismiss()
              }
            }
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          modifier = Modifier.weight(1.4f).heightIn(min = 48.dp).testTag("resize_apply_btn")
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("সাইজ প্রয়োগ করুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
