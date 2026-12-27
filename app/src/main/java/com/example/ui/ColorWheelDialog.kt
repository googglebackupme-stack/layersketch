package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorWheelDialog(
  initialColor: Color,
  recentColors: List<Color> = emptyList(),
  onColorSelected: (Color) -> Unit,
  onDismiss: () -> Unit
) {
  val initialHsv = remember(initialColor) {
    FloatArray(3).also { android.graphics.Color.colorToHSV(initialColor.toArgb(), it) }
  }
  var hue by remember(initialColor) { mutableFloatStateOf(initialHsv[0]) }
  var saturation by remember(initialColor) { mutableFloatStateOf(initialHsv[1]) }
  var value by remember(initialColor) { mutableFloatStateOf(initialHsv[2].coerceIn(0.05f, 1.0f)) }

  val currentColor = Color.hsv(hue, saturation, value)
  var hexInput by remember(initialColor) {
    mutableStateOf(String.format("#%06X", 0xFFFFFF and initialColor.toArgb()))
  }
  var hexError by remember { mutableStateOf(false) }

  fun syncHexFromHsv() {
    val c = Color.hsv(hue, saturation, value)
    hexInput = String.format("#%06X", 0xFFFFFF and c.toArgb())
    hexError = false
  }

  val quickSwatches = listOf(
    Color(0xFF17352B), // Deep Ink Green
    Color(0xFF0C0F15), // Deep Black
    Color(0xFF5E6774), // Graphite Grey
    Color(0xFFFFFFFF), // White
    Color(0xFF0E6B4F), // Primary Green
    Color(0xFFD97706), // Amber
    Color(0xFF39FF14), // Electric Lime
    Color(0xFFE11D48), // Rose Wash
    Color(0xFFEF4444), // Red
    Color(0xFFF97316), // Orange
    Color(0xFFEAB308), // Yellow
    Color(0xFF22C55E), // Green
    Color(0xFF06B6D4), // Cyan
    Color(0xFF3B82F6), // Blue
    Color(0xFFA855F7), // Purple
    Color(0xFF78350F)  // Brown
  )

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = AkibukiRadii.SheetTop,
    containerColor = AkibukiColors.LightBackground,
    contentColor = AkibukiColors.LightInk
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "রঙ বাছাই করুন",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Interactive Rainbow Color Wheel
      Box(modifier = Modifier.size(196.dp), contentAlignment = Alignment.Center) {
        Canvas(
          modifier = Modifier
            .size(196.dp)
            .pointerInput(Unit) {
              detectDragGestures { change, _ ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val pos = change.position
                val angle = Math.toDegrees(atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble())).toFloat()
                hue = (angle + 360f) % 360f
                syncHexFromHsv()
                change.consume()
              }
            }
            .pointerInput(Unit) {
              detectTapGestures { pos ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val angle = Math.toDegrees(atan2((pos.y - center.y).toDouble(), (pos.x - center.x).toDouble())).toFloat()
                hue = (angle + 360f) % 360f
                syncHexFromHsv()
              }
            }
        ) {
          val radius = size.minDimension / 2f - 20f
          val center = Offset(size.width / 2f, size.height / 2f)
          drawCircle(
            brush = Brush.sweepGradient(
              listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
              center = center
            ),
            radius = radius,
            center = center,
            style = Stroke(width = 32f)
          )
          val rad = Math.toRadians(hue.toDouble())
          val handleX = center.x + cos(rad).toFloat() * radius
          val handleY = center.y + sin(rad).toFloat() * radius
          drawCircle(color = Color.White, radius = 14f, center = Offset(handleX, handleY))
          drawCircle(color = AkibukiColors.LightInk, radius = 14f, center = Offset(handleX, handleY), style = Stroke(width = 2.5f))
        }

        // Center Live Color Circle
        Box(
          modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .background(currentColor)
            .border(3.dp, Color.White, CircleShape)
            .border(1.dp, AkibukiColors.LightBorder, CircleShape)
        )
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Color Code Input
      OutlinedTextField(
        value = hexInput,
        onValueChange = { raw ->
          val cleaned = raw.uppercase().take(7)
          hexInput = cleaned
          val candidate = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
          if (candidate.length == 7) {
            try {
              val parsed = android.graphics.Color.parseColor(candidate)
              val hsv = FloatArray(3)
              android.graphics.Color.colorToHSV(parsed, hsv)
              hue = hsv[0]
              saturation = hsv[1]
              value = hsv[2].coerceIn(0.05f, 1.0f)
              hexError = false
            } catch (_: Exception) {
              hexError = true
            }
          } else {
            hexError = false
          }
        },
        label = { Text("রঙ কোড (যেমন #0E6B4F)", fontFamily = HindSiliguri, fontSize = 12.sp) },
        isError = hexError,
        singleLine = true,
        shape = AkibukiRadii.Chip,
        colors = OutlinedTextFieldDefaults.colors(
          focusedBorderColor = AkibukiColors.LightPrimary,
          focusedLabelColor = AkibukiColors.LightPrimary,
          cursorColor = AkibukiColors.LightPrimary
        ),
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(12.dp))

      // Saturation Slider
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("গাঢ়ত্ব", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightSecondary)
        Text("${toBanglaDigits((saturation * 100).toInt())}%", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
      }
      Slider(
        value = saturation,
        onValueChange = {
          saturation = it
          syncHexFromHsv()
        },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(
          thumbColor = AkibukiColors.LightPrimary,
          activeTrackColor = AkibukiColors.LightPrimary,
          inactiveTrackColor = AkibukiColors.LightBorder
        ),
        modifier = Modifier.fillMaxWidth()
      )

      // Brightness / Value Slider
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("উজ্জ্বলতা", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightSecondary)
        Text("${toBanglaDigits((value * 100).toInt())}%", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
      }
      Slider(
        value = value,
        onValueChange = {
          value = it
          syncHexFromHsv()
        },
        valueRange = 0.05f..1.0f,
        colors = SliderDefaults.colors(
          thumbColor = AkibukiColors.LightPrimary,
          activeTrackColor = AkibukiColors.LightPrimary,
          inactiveTrackColor = AkibukiColors.LightBorder
        ),
        modifier = Modifier.fillMaxWidth()
      )

      // Recent Colors History
      if (recentColors.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "সাম্প্রতিক রঙ",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk,
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(6.dp))
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          items(recentColors.take(10)) { color ->
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, AkibukiColors.LightBorder, CircleShape)
                .clickable {
                  onColorSelected(color)
                  onDismiss()
                }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      Text(
        text = "দ্রুত রঙ",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk,
        modifier = Modifier.fillMaxWidth()
      )
      Spacer(modifier = Modifier.height(6.dp))

      // Quick Artist Swatches
      quickSwatches.chunked(6).forEach { rowColors ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          rowColors.forEach { color ->
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(34.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                .clickable {
                  onColorSelected(color)
                  onDismiss()
                }
            )
          }
          repeat(6 - rowColors.size) {
            Spacer(modifier = Modifier.size(48.dp))
          }
        }
      }

      Spacer(modifier = Modifier.height(16.dp))

      Button(
        onClick = {
          onColorSelected(currentColor)
          onDismiss()
        },
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = AkibukiColors.LightPrimary,
          contentColor = Color.White
        ),
        shape = AkibukiRadii.Button
      ) {
        Text(
          "রঙ নির্বাচন করুন",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}
