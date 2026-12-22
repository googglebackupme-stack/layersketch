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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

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
    Color(0xFF222833), // 2B Graphite Black
    Color(0xFF0C0F15), // Deep Black
    Color(0xFF5E6774), // Graphite Grey
    Color(0xFFFFFFFF), // White
    Color(0xFF00FFCC), // Neon Cyan Glow
    Color(0xFFFF007F), // Neon Pink Glow
    Color(0xFF39FF14), // Neon Electric Lime
    Color(0xFFE11D48), // Watercolor Rose Wash
    Color(0xFFEF4444), // Red
    Color(0xFFF97316), // Orange
    Color(0xFFEAB308), // Yellow
    Color(0xFF22C55E), // Green
    Color(0xFF06B6D4), // Cyan
    Color(0xFF3B82F6), // Blue
    Color(0xFFA855F7), // Purple
    Color(0xFF78350F)  // Brown
  )

  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .width(326.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(16.dp))
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Text(
        text = "Color Wheel / কালার সিলেক্টর",
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = Color(0xFF1E293B)
      )

      Spacer(modifier = Modifier.height(10.dp))

      // Interactive Rainbow Color Wheel
      Box(modifier = Modifier.size(184.dp), contentAlignment = Alignment.Center) {
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(184.dp)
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
          val radius = size.minDimension / 2f - 16f
          val center = Offset(size.width / 2f, size.height / 2f)
          drawCircle(
            brush = Brush.sweepGradient(
              listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
              center = center
            ),
            radius = radius,
            center = center,
            style = Stroke(width = 28f)
          )
          val rad = Math.toRadians(hue.toDouble())
          val handleX = center.x + cos(rad).toFloat() * radius
          val handleY = center.y + sin(rad).toFloat() * radius
          drawCircle(color = Color.White, radius = 12f, center = Offset(handleX, handleY))
          drawCircle(color = Color.Black, radius = 12f, center = Offset(handleX, handleY), style = Stroke(width = 2f))
        }

        // Center Live Color Circle
        Box(
          modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(currentColor)
            .border(3.dp, Color.White, CircleShape)
            .border(1.dp, Color(0xFFCBD5E1), CircleShape)
        )
      }

      Spacer(modifier = Modifier.height(8.dp))

      // HEX Color Code Input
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
        label = { Text("HEX Code (e.g. #0284C7)", fontSize = 11.sp) },
        isError = hexError,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(8.dp))

      // Saturation Slider
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Saturation / গাঢ়ত্ব", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF64748B))
        Text("${(saturation * 100).toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF007ACC))
      }
      Slider(
        value = saturation,
        onValueChange = {
          saturation = it
          syncHexFromHsv()
        },
        valueRange = 0f..1f,
        colors = SliderDefaults.colors(thumbColor = Color(0xFF007ACC), activeTrackColor = Color(0xFF007ACC)),
        modifier = Modifier.fillMaxWidth().height(24.dp)
      )

      // Brightness / Value Slider
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Brightness / উজ্জ্বলতা", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF64748B))
        Text("${(value * 100).toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF007ACC))
      }
      Slider(
        value = value,
        onValueChange = {
          value = it
          syncHexFromHsv()
        },
        valueRange = 0.05f..1.0f,
        colors = SliderDefaults.colors(thumbColor = Color(0xFF007ACC), activeTrackColor = Color(0xFF007ACC)),
        modifier = Modifier.fillMaxWidth().height(24.dp)
      )

      // Recent Colors History (persisted across sessions)
      if (recentColors.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "Recent / সাম্প্রতিক রঙ",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF334155),
          modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        LazyRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          items(recentColors.take(10)) { color ->
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, Color(0xFF94A3B8), CircleShape)
                .clickable {
                  onColorSelected(color)
                  onDismiss()
                }
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Quick Artist Swatches
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        quickSwatches.take(8).forEach { color ->
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(color)
              .border(1.dp, Color(0xFFD1D5DB), CircleShape)
              .clickable {
                onColorSelected(color)
                onDismiss()
              }
          )
        }
      }
      Spacer(modifier = Modifier.height(6.dp))
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        quickSwatches.drop(8).forEach { color ->
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(color)
              .border(1.dp, Color(0xFFD1D5DB), CircleShape)
              .clickable {
                onColorSelected(color)
                onDismiss()
              }
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Button(
        onClick = {
          onColorSelected(currentColor)
          onDismiss()
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF007ACC)),
        shape = RoundedCornerShape(10.dp)
      ) {
        Text("Apply Color / নির্বাচন করুন", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
      }
    }
  }
}
