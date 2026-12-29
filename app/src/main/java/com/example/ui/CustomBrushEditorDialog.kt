package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.model.BrushParamSnapshot
import com.example.model.CustomBrushPreset
import com.example.model.DrawingToolType
import com.example.model.PaperTextureType
import com.example.model.PencilStroke
import com.example.model.PressureCurvePreset
import com.example.model.StrokePoint
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private val EditableBaseTools: List<Pair<DrawingToolType, String>> = listOf(
  DrawingToolType.PENCIL to "পেন্সিল",
  DrawingToolType.BRUSH_PEN to "ব্রাশ কলম",
  DrawingToolType.DIP_PEN to "ক্যালিগ্রাফি নিব",
  DrawingToolType.TECH_PEN to "টেক পেন",
  DrawingToolType.CHARCOAL to "চারকোল",
  DrawingToolType.WATERCOLOR to "জলরঙ",
  DrawingToolType.FLAT_BRISTLE to "ফ্ল্যাট ব্রিসল",
  DrawingToolType.DRY_FAN_BRUSH to "ফ্যান ব্রাশ",
  DrawingToolType.PALETTE_KNIFE to "প্যালেট নাইফ",
  DrawingToolType.OIL_PASTEL to "অয়েল প্যাস্টেল",
  DrawingToolType.SOFT_CHALK to "সফট চক",
  DrawingToolType.METALLIC_GOLD_PEN to "সোনালি কালি",
  DrawingToolType.AIRBRUSH to "এয়ারব্রাশ",
  DrawingToolType.MARKER to "মার্কার"
)

/**
 * Full Custom Brush Editor dialog ("নিজের ব্রাশ বানান") matching the light আঁকিবুঁকি design system.
 * Includes live preview stroke, calligraphy flat-nib angle & width preview, and interactive
 * 3-point pressure curve editor.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomBrushEditorDialog(
  initialPreset: CustomBrushPreset,
  isExistingPreset: Boolean,
  previewColor: Color,
  paperTexture: PaperTextureType,
  onSave: (CustomBrushPreset) -> Unit,
  onDuplicate: (CustomBrushPreset) -> Unit,
  onDelete: (CustomBrushPreset) -> Unit,
  onDismiss: () -> Unit
) {
  var brushName by remember(initialPreset.id) { mutableStateOf(initialPreset.name) }
  var params by remember(initialPreset.id) {
    mutableStateOf(
      initialPreset.params.copy(
        isCustomBrush = true,
        customBrushName = initialPreset.name
      )
    )
  }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false
    )
  ) {
    Column(
      modifier = Modifier
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .fillMaxWidth(0.95f)
        .widthIn(max = 420.dp)
        .fillMaxHeight(0.92f)
        .clip(AkibukiRadii.Card)
        .background(AkibukiColors.LightBackground)
        .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
    ) {
      // Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightSurface)
          .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = if (isExistingPreset) "ব্রাশ সম্পাদনা" else "নিজের ব্রাশ বানান",
          fontFamily = HindSiliguri,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }
      }

      // Live preview stroke rendered through the real RealisticPencilEngine
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(74.dp)
          .background(Color.White)
          .border(1.dp, AkibukiColors.LightBorder)
          .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(52.dp)) {
          val w = size.width
          val h = size.height
          val steps = 32
          val p0 = Offset(14f, h * 0.72f)
          val p1 = Offset(w * 0.34f, h * 0.08f)
          val p2 = Offset(w * 0.66f, h * 0.92f)
          val p3 = Offset(w - 14f, h * 0.28f)
          val pts = List(steps + 1) { i ->
            val t = i.toFloat() / steps.toFloat()
            val mt = 1f - t
            val x = mt * mt * mt * p0.x + 3f * mt * mt * t * p1.x + 3f * mt * t * t * p2.x + t * t * t * p3.x
            val y = mt * mt * mt * p0.y + 3f * mt * mt * t * p1.y + 3f * mt * t * t * p2.y + t * t * t * p3.y
            val pressure = (0.14f + 0.84f * sin(t * PI).toFloat()).coerceIn(0.1f, 1.0f)
            StrokePoint(offset = Offset(x, y), pressure = pressure, timestampMs = i * 16L)
          }
          val previewStroke = PencilStroke(
            id = "custom_brush_live_preview",
            points = pts,
            color = previewColor,
            width = params.baseWidth.coerceIn(1.5f, 30f),
            opacity = params.baseOpacity.coerceIn(0.08f, 1f),
            pencilGrade = initialPreset.baseGradeCode,
            isEraser = false,
            brushSnapshot = params.copy(customBrushName = brushName.trim().ifBlank { "আমার ব্রাশ" })
          )
          drawIntoCanvas { c ->
            RealisticPencilEngine.drawStroke(
              canvas = c.nativeCanvas,
              stroke = previewStroke,
              scale = 1f,
              layerAlpha = 1f,
              paperTexture = paperTexture
            )
          }
        }
      }

      // Scrollable editor body
      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        OutlinedTextField(
          value = brushName,
          onValueChange = { brushName = it.take(36) },
          singleLine = true,
          label = { Text("ব্রাশের নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            unfocusedBorderColor = AkibukiColors.LightBorder,
            focusedLabelColor = AkibukiColors.LightPrimary,
            focusedTextColor = AkibukiColors.LightInk,
            unfocusedTextColor = AkibukiColors.LightInk
          ),
          modifier = Modifier.fillMaxWidth().testTag("custom_brush_name_input")
        )

        // Base tool type chips
        EditorSectionCard(title = "মূল ব্রাশের ধরন") {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            EditableBaseTools.forEach { (tool, label) ->
              val selected = params.baseToolType == tool
              Surface(
                onClick = { params = params.copy(baseToolType = tool) },
                shape = AkibukiRadii.Chip,
                color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                modifier = Modifier.height(48.dp)
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                  Text(
                    text = label,
                    fontFamily = HindSiliguri,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else AkibukiColors.LightInk
                  )
                }
              }
            }
          }
        }

        // Core brush parameters
        EditorSectionCard(title = "মূল সেটিংস") {
          EditorSlider(
            label = "আকার",
            valueText = toBanglaDigits(params.baseWidth.roundToInt()),
            value = params.baseWidth,
            range = 1f..48f,
            onChange = { params = params.copy(baseWidth = it) }
          )
          EditorSlider(
            label = "অপ্যাসিটি",
            valueText = "${toBanglaDigits((params.baseOpacity * 100).roundToInt())}%",
            value = params.baseOpacity,
            range = 0.08f..1f,
            onChange = { params = params.copy(baseOpacity = it) }
          )
          EditorSlider(
            label = "ফ্লো (Flow)",
            valueText = "${toBanglaDigits((params.flow * 100).roundToInt())}%",
            value = params.flow,
            range = 0.1f..1f,
            onChange = { params = params.copy(flow = it) }
          )
          EditorSlider(
            label = "স্পেসিং",
            valueText = "${toBanglaDigits((params.spacing * 100).roundToInt())}%",
            value = params.spacing,
            range = 0.06f..1.2f,
            onChange = { params = params.copy(spacing = it) }
          )
          EditorSlider(
            label = "স্ক্যাটার",
            valueText = "${toBanglaDigits((params.scatter * 100).roundToInt())}%",
            value = params.scatter,
            range = 0f..1f,
            onChange = { params = params.copy(scatter = it) }
          )
          EditorSlider(
            label = "ঘূর্ণন (Rotation)",
            valueText = "${toBanglaDigits(params.rotationDeg.roundToInt())}°",
            value = params.rotationDeg,
            range = 0f..180f,
            onChange = { params = params.copy(rotationDeg = it) }
          )
          EditorSlider(
            label = "শুরুর টেপার",
            valueText = "${toBanglaDigits((params.taperStart * 100).roundToInt())}%",
            value = params.taperStart,
            range = 0f..0.44f,
            onChange = { params = params.copy(taperStart = it) }
          )
          EditorSlider(
            label = "শেষের টেপার",
            valueText = "${toBanglaDigits((params.taperEnd * 100).roundToInt())}%",
            value = params.taperEnd,
            range = 0f..0.44f,
            onChange = { params = params.copy(taperEnd = it) }
          )
          EditorSlider(
            label = "কাগজের টেক্সচার",
            valueText = "${toBanglaDigits((params.toothSensitivity * 100).roundToInt())}%",
            value = params.toothSensitivity,
            range = 0f..1f,
            onChange = { params = params.copy(toothSensitivity = it) }
          )
        }

        // Calligraphy nib section (angle 0..90 deg + width ratio + visual nib preview)
        EditorSectionCard(title = "ক্যালিগ্রাফি নিব") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(AkibukiColors.LightBackground)
                .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(12.dp)),
              contentAlignment = Alignment.Center
            ) {
              Canvas(modifier = Modifier.size(48.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                drawCircle(
                  color = AkibukiColors.LightBorder,
                  radius = size.minDimension * 0.42f,
                  style = Stroke(width = 1.5f)
                )
                rotate(degrees = -params.nibAngleDeg, pivot = Offset(cx, cy)) {
                  val halfLen = size.minDimension * 0.34f
                  val nibHalfThick = (halfLen * params.nibWidthRatio).coerceAtLeast(3f)
                  drawOval(
                    color = AkibukiColors.LightPrimary,
                    topLeft = Offset(cx - halfLen, cy - nibHalfThick),
                    size = androidx.compose.ui.geometry.Size(halfLen * 2f, nibHalfThick * 2f)
                  )
                }
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (params.usesCalligraphyNib) "চ্যাপ্টা কলম নিব চালু" else "গোল সাধারণ নিব",
                fontFamily = HindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (params.usesCalligraphyNib) AkibukiColors.LightPrimary else AkibukiColors.LightInk
              )
              Text(
                text = "প্রস্থ ৮৮%-এর নিচে আনলেই খাঁটি ক্যালিগ্রাফি অ্যাঙ্গেল কাজ করবে",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                color = AkibukiColors.LightSecondary
              )
            }
          }
          EditorSlider(
            label = "নিব অ্যাঙ্গেল",
            valueText = "${toBanglaDigits(params.nibAngleDeg.roundToInt())}°",
            value = params.nibAngleDeg,
            range = 0f..90f,
            onChange = { params = params.copy(nibAngleDeg = it) }
          )
          EditorSlider(
            label = "নিব প্রস্থ অনুপাত",
            valueText = "${toBanglaDigits((params.nibWidthRatio * 100).roundToInt())}%",
            value = params.nibWidthRatio,
            range = 0.12f..1.0f,
            onChange = { params = params.copy(nibWidthRatio = it) }
          )
        }

        // Pressure Curve Editor (presets + 3 draggable control points + toggles)
        EditorSectionCard(title = "চাপ প্রতিক্রিয়া (Pressure Curve)") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            PressureCurvePreset.values().forEach { preset ->
              val selected = params.pressurePreset == preset
              Surface(
                onClick = {
                  params = params.copy(
                    pressurePreset = preset,
                    pressureControlY = preset.controlY
                  )
                },
                shape = AkibukiRadii.Chip,
                color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                modifier = Modifier.weight(1f).height(48.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = preset.labelBn,
                    fontFamily = HindSiliguri,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else AkibukiColors.LightInk
                  )
                }
              }
            }
          }

          PressureCurveCanvas(
            controlY = if (params.pressureControlY.size == 3) params.pressureControlY else PressureCurvePreset.NORMAL.controlY,
            enabled = params.pressurePreset != PressureCurvePreset.OFF,
            onChange = { updated ->
              params = params.copy(
                pressurePreset = PressureCurvePreset.NORMAL,
                pressureControlY = updated
              )
            }
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("সাইজে প্রযোজ্য", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk)
            Switch(
              checked = params.pressureToSize,
              onCheckedChange = { params = params.copy(pressureToSize = it) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AkibukiColors.LightPrimary
              )
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("অপ্যাসিটিতে প্রযোজ্য", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk)
            Switch(
              checked = params.pressureToOpacity,
              onCheckedChange = { params = params.copy(pressureToOpacity = it) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AkibukiColors.LightPrimary
              )
            )
          }
        }

        if (isExistingPreset) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = {
                val finalName = brushName.trim().ifBlank { initialPreset.name }
                onDuplicate(
                  initialPreset.copy(
                    id = "custom_${java.util.UUID.randomUUID().toString().take(8)}",
                    name = "$finalName (কপি)",
                    params = params.copy(isCustomBrush = true, customBrushName = "$finalName (কপি)")
                  )
                )
              },
              shape = AkibukiRadii.Button,
              border = BorderStroke(1.dp, AkibukiColors.LightBorder),
              modifier = Modifier.weight(1f).height(48.dp)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = AkibukiColors.LightInk)
              Spacer(Modifier.width(6.dp))
              Text("কপি", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
              onClick = { showDeleteConfirm = true },
              shape = AkibukiRadii.Button,
              border = BorderStroke(1.dp, AkibukiColors.RecordRed),
              modifier = Modifier.weight(1f).height(48.dp)
            ) {
              Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp), tint = AkibukiColors.RecordRed)
              Spacer(Modifier.width(6.dp))
              Text("মুছুন", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.RecordRed, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }

      // Footer buttons
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightSurface)
          .border(1.dp, AkibukiColors.LightBorder)
          .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onDismiss,
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          modifier = Modifier.weight(1f).height(48.dp)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        }
        Button(
          onClick = {
            val cleanName = brushName.trim().ifBlank { "আমার ব্রাশ" }
            onSave(
              initialPreset.copy(
                name = cleanName,
                params = params.copy(isCustomBrush = true, customBrushName = cleanName)
              )
            )
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          modifier = Modifier.weight(1f).height(48.dp).testTag("custom_brush_save_btn")
        ) {
          Text("সংরক্ষণ", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }
  }

  if (showDeleteConfirm) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "ব্রাশ মুছে ফেলবেন?",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          text = "“${initialPreset.name}” তালিকা থেকে মুছে যাবে। আগে আঁকা স্ট্রোক বা পুরোনো ড্রাফট বদলাবে না।",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDelete(initialPreset)
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          shape = AkibukiRadii.Button
        ) {
          Text("মুছুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }
}

@Composable
private fun PressureCurveCanvas(
  controlY: List<Float>,
  enabled: Boolean,
  onChange: (List<Float>) -> Unit
) {
  var draggingIndex by remember { mutableIntStateOf(-1) }
  val xs = listOf(0.25f, 0.50f, 0.75f)
  val curY = remember(controlY) { controlY }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(128.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(AkibukiColors.LightBackground)
      .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(12.dp))
      .padding(10.dp)
      .pointerInput(enabled, curY) {
        if (!enabled) return@pointerInput
        detectDragGestures(
          onDragStart = { start ->
            val w = size.width.toFloat().coerceAtLeast(1f)
            val h = size.height.toFloat().coerceAtLeast(1f)
            draggingIndex = xs.indices.minByOrNull { idx ->
              val px = xs[idx] * w
              val py = (1f - curY[idx]) * h
              hypot(start.x - px, start.y - py)
            } ?: -1
          },
          onDragEnd = { draggingIndex = -1 },
          onDragCancel = { draggingIndex = -1 },
          onDrag = { change, _ ->
            if (draggingIndex in 0..2) {
              val h = size.height.toFloat().coerceAtLeast(1f)
              val newVal = (1f - change.position.y / h).coerceIn(0.05f, 1.0f)
              val next = curY.toMutableList()
              next[draggingIndex] = newVal
              onChange(next)
              change.consume()
            }
          }
        )
      }
  ) {
    Canvas(modifier = Modifier.fillMaxWidth().height(108.dp)) {
      val w = size.width
      val h = size.height
      // Subtle grid lines
      for (i in 1..3) {
        val f = i / 4f
        drawLine(AkibukiColors.LightBorder, Offset(w * f, 0f), Offset(w * f, h), strokeWidth = 1f)
        drawLine(AkibukiColors.LightBorder, Offset(0f, h * f), Offset(w, h * f), strokeWidth = 1f)
      }
      val pts = buildList {
        add(Offset(0f, if (enabled) h * 0.96f else 0f))
        xs.forEachIndexed { i, x ->
          val y = if (enabled) (1f - curY[i]) * h else 0f
          add(Offset(w * x, y))
        }
        add(Offset(w, 0f))
      }
      val path = Path().apply {
        moveTo(pts.first().x, pts.first().y)
        for (i in 1 until pts.size) {
          lineTo(pts[i].x, pts[i].y)
        }
      }
      drawPath(
        path = path,
        color = if (enabled) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
      )
      if (enabled) {
        xs.forEachIndexed { i, x ->
          val c = Offset(w * x, (1f - curY[i]) * h)
          drawCircle(Color.White, radius = 12f, center = c)
          drawCircle(
            color = if (draggingIndex == i) AkibukiColors.LightAmber else AkibukiColors.LightPrimary,
            radius = 12f,
            center = c,
            style = Stroke(width = 3f)
          )
        }
      }
    }
  }
}

@Composable
private fun EditorSectionCard(
  title: String,
  content: @Composable () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Card)
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Text(
      text = title,
      fontFamily = HindSiliguri,
      fontSize = 14.sp,
      fontWeight = FontWeight.Bold,
      color = AkibukiColors.LightInk
    )
    content()
  }
}

@Composable
private fun EditorSlider(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(text = label, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = AkibukiColors.LightInk)
      Text(text = valueText, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onChange,
      valueRange = range,
      colors = SliderDefaults.colors(
        thumbColor = AkibukiColors.LightPrimary,
        activeTrackColor = AkibukiColors.LightPrimary,
        inactiveTrackColor = AkibukiColors.LightSurfaceSoft
      )
    )
  }
}
