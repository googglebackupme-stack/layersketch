package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.model.TracingFontStyle

import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection

data class TracingTextConfig(
  val text: String,
  val size: Float,
  val opacity: Float,
  val fontStyle: TracingFontStyle,
  val lineSpacing: Float,
  val alignCenter: Boolean,
  val offsetY: Float,
  val isOutlineMode: Boolean = false,
  val showBaselineGuide: Boolean = false
)

@Composable
fun AddTextDialog(
  initialText: String = "",
  initialSize: Float = 108f,
  initialOpacity: Float = 0.48f,
  initialFontStyle: TracingFontStyle = TracingFontStyle.HIND_SILIGURI,
  initialLineSpacing: Float = 1.42f,
  initialAlignCenter: Boolean = true,
  initialOffsetY: Float = 0f,
  initialOutlineMode: Boolean = false,
  initialShowBaselineGuide: Boolean = false,
  onAddText: (TracingTextConfig) -> Unit,
  onDismiss: () -> Unit
) {
  var text by remember { mutableStateOf(initialText) }
  var textSize by remember { mutableFloatStateOf(initialSize) }
  var tracingOpacity by remember { mutableFloatStateOf(initialOpacity) }
  var selectedFont by remember { mutableStateOf(initialFontStyle) }
  var lineSpacing by remember { mutableFloatStateOf(initialLineSpacing) }
  var alignCenter by remember { mutableStateOf(initialAlignCenter) }
  var offsetY by remember { mutableFloatStateOf(initialOffsetY) }
  var isOutlineMode by remember { mutableStateOf(initialOutlineMode) }
  var showBaselineGuide by remember { mutableStateOf(initialShowBaselineGuide) }
  var fontFilter by remember { mutableStateOf("ALL") } // ALL, BN, AR, EN

  val filteredFonts = remember(fontFilter) {
    when (fontFilter) {
      "BN" -> TracingFontStyle.values().filter { it == TracingFontStyle.HIND_SILIGURI || it == TracingFontStyle.TIRO_BANGLA || it == TracingFontStyle.GALADA }
      "AR" -> TracingFontStyle.values().filter { it.isRtl }
      "EN" -> TracingFontStyle.values().filter { !it.isRtl && it != TracingFontStyle.HIND_SILIGURI && it != TracingFontStyle.TIRO_BANGLA && it != TracingFontStyle.GALADA }
      else -> TracingFontStyle.values().toList()
    }
  }

  val selectedFontFamily = remember(selectedFont) {
    FontFamily(Font(selectedFont.fontResId))
  }

  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .width(356.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFD1D5DB), RoundedCornerShape(16.dp))
        .padding(16.dp)
        .verticalScroll(rememberScrollState()),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            Icons.Default.TextFields,
            contentDescription = "Tracing Text Guide",
            tint = Color(0xFF7C3AED),
            modifier = Modifier.size(20.dp)
          )
          Column {
            Text(
              text = "ট্রেসিং টেক্সট গাইড (হাত ঘোরানো)",
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A)
            )
            Text(
              text = "ফন্টে সাজিয়ে হালকা ছায়ার ওপর সুন্দর করে লিখুন",
              fontSize = 9.5.sp,
              color = Color(0xFF64748B)
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(
            Icons.Default.Close,
            contentDescription = "Close",
            tint = Color(0xFF64748B),
            modifier = Modifier.size(20.dp)
          )
        }
      }

      // Non-Export Guarantee Banner
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF5F3FF))
          .border(1.dp, Color(0xFFDDD6FE), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          Icons.Default.VisibilityOff,
          contentDescription = null,
          tint = Color(0xFF6D28D9),
          modifier = Modifier.size(14.dp)
        )
        Text(
          text = "ট্রেসিং টেক্সট এক্সপোর্টে বা ভিডিওতে আসবে না—শুধু আপনার হাতের লেখাটিই থাকবে।",
          fontSize = 9.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF5B21B6)
        )
      }

      // Text Input (Auto-switches RTL for Arabic calligraphy fonts)
      CompositionLocalProvider(
        LocalLayoutDirection provides if (selectedFont.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
      ) {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = { Text(if (selectedFont.isRtl) "আরবি লেখা টাইপ করুন (RTL)" else "বাংলা, আরবি বা ইংরেজি লেখা টাইপ করুন", fontSize = 11.5.sp) },
          placeholder = {
            Text(
              if (selectedFont.isRtl) "بسم الله الرحمن الرحيم" else "যেমন: আমার সোনার বাংলা\nঅথবা بسم الله",
              fontSize = 11.sp
            )
          },
          textStyle = TextStyle(
            fontFamily = selectedFontFamily,
            fontSize = 16.sp,
            textDirection = if (selectedFont.isRtl) TextDirection.Rtl else TextDirection.Content
          ),
          modifier = Modifier.fillMaxWidth(),
          singleLine = false,
          maxLines = 4
        )
      }

      // Live Preview Box
      val previewText = if (text.isBlank()) selectedFont.sampleText else text
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(10.dp))
          .background(Color(0xFFFAF9F6))
          .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
          .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = if (alignCenter) Alignment.CenterHorizontally else if (selectedFont.isRtl) Alignment.End else Alignment.Start
      ) {
        Text(
          text = "প্রিভিউ (${selectedFont.label}${if (selectedFont.isRtl) " • RTL" else ""}${if (isOutlineMode) " • আউটলাইন" else " • ছাপ"} • ${(tracingOpacity * 100).toInt()}%)",
          fontSize = 9.sp,
          color = Color(0xFF94A3B8),
          fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = previewText,
          style = TextStyle(
            fontFamily = selectedFontFamily,
            fontSize = (textSize * 0.26f).coerceIn(18f, 38f).sp,
            lineHeight = ((textSize * 0.26f).coerceIn(18f, 38f) * lineSpacing).sp,
            color = if (isOutlineMode) Color(0xFF475569).copy(alpha = (tracingOpacity + 0.15f).coerceIn(0.25f, 0.95f))
            else Color(0xFF0F172A).copy(alpha = tracingOpacity.coerceIn(0.15f, 0.90f)),
            textAlign = when {
              alignCenter -> TextAlign.Center
              selectedFont.isRtl -> TextAlign.Right
              else -> TextAlign.Start
            },
            textDirection = if (selectedFont.isRtl) TextDirection.Rtl else TextDirection.Content
          ),
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.fillMaxWidth()
        )
        if (showBaselineGuide) {
          Spacer(modifier = Modifier.height(2.dp))
          Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF0284C7).copy(alpha = 0.4f)))
        }
      }

      // Font Category Filter & Selector Strip (Bangla + Arabic RTL + English Calligraphy Fonts)
      Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
          text = "ফন্ট স্টাইল (বাংলা, আরবি RTL ও ইংরেজি):",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          color = Color(0xFF334155)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("ALL" to "সব", "BN" to "বাংলা", "AR" to "আরবি", "EN" to "English").forEach { (key, label) ->
            val active = fontFilter == key
            Box(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(if (active) Color(0xFF7C3AED) else Color(0xFFF1F5F9))
                .clickable { fontFilter = key }
                .padding(vertical = 8.dp),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (active) Color.White else Color(0xFF334155)
              )
            }
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(filteredFonts) { font ->
            val isSelected = selectedFont == font
            val chipFamily = remember(font) { FontFamily(Font(font.fontResId)) }
            Column(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSelected) Color(0xFFF5F3FF) else Color(0xFFF8FAFC))
                .border(
                  width = if (isSelected) 1.5.dp else 1.dp,
                  color = if (isSelected) Color(0xFF7C3AED) else Color(0xFFE2E8F0),
                  shape = RoundedCornerShape(8.dp)
                )
                .clickable { selectedFont = font }
                .padding(horizontal = 10.dp, vertical = 7.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = font.sampleText,
                style = TextStyle(
                  fontFamily = chipFamily,
                  fontSize = 14.sp,
                  color = if (isSelected) Color(0xFF6D28D9) else Color(0xFF1E293B),
                  textDirection = if (font.isRtl) TextDirection.Rtl else TextDirection.Content
                ),
                maxLines = 1
              )
              Text(
                text = "${font.label} • ${font.categoryLabel}",
                fontSize = 8.5.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) Color(0xFF7C3AED) else Color(0xFF64748B)
              )
            }
          }
        }
      }

      // Tracing Mode Toggles (Watermark Fill vs Hollow Outline + Matra/Baseline Guide)
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (!isOutlineMode) Color(0xFFF5F3FF) else Color(0xFFF8FAFC))
            .border(1.dp, if (!isOutlineMode) Color(0xFF7C3AED) else Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
            .clickable { isOutlineMode = false }
            .padding(vertical = 8.dp),
          contentAlignment = Alignment.Center
        ) {
          Text("হালকা ছাপ (Fill)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (!isOutlineMode) Color(0xFF6D28D9) else Color(0xFF475569))
        }
        Box(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isOutlineMode) Color(0xFFF5F3FF) else Color(0xFFF8FAFC))
            .border(1.dp, if (isOutlineMode) Color(0xFF7C3AED) else Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
            .clickable { isOutlineMode = true }
            .padding(vertical = 8.dp),
          contentAlignment = Alignment.Center
        ) {
          Text("ফাঁপা আউটলাইন", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isOutlineMode) Color(0xFF6D28D9) else Color(0xFF475569))
        }
      }
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(8.dp))
          .background(if (showBaselineGuide) Color(0xFFE0F2FE) else Color(0xFFF8FAFC))
          .border(1.dp, if (showBaselineGuide) Color(0xFF0284C7) else Color(0xFFE2E8F0), RoundedCornerShape(8.dp))
          .clickable { showBaselineGuide = !showBaselineGuide }
          .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
      ) {
        Text(
          text = if (showBaselineGuide) "✓ মাত্রা ও বেসলাইন গাইড চালু আছে" else "মাত্রা ও বেসলাইন গাইড দেখান (ঐচ্ছিক)",
          fontSize = 10.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (showBaselineGuide) Color(0xFF0369A1) else Color(0xFF475569)
        )
      }

      // Sliders: Font Size & Tracing Opacity
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("ফন্ট সাইজ (Size):", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
          Text("${textSize.toInt()} px", fontSize = 10.5.sp, color = Color(0xFF7C3AED), fontWeight = FontWeight.Bold)
        }
        Slider(
          value = textSize,
          onValueChange = { textSize = it },
          valueRange = 40f..220f,
          colors = SliderDefaults.colors(thumbColor = Color(0xFF7C3AED), activeTrackColor = Color(0xFF7C3AED)),
          modifier = Modifier.fillMaxWidth().height(26.dp)
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("ট্রেসিং অপাসিটি (কতটা স্পষ্ট থাকবে):", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
          Text("${(tracingOpacity * 100).toInt()}%", fontSize = 10.5.sp, color = Color(0xFF7C3AED), fontWeight = FontWeight.Bold)
        }
        Slider(
          value = tracingOpacity,
          onValueChange = { tracingOpacity = it },
          valueRange = 0.15f..0.85f,
          colors = SliderDefaults.colors(thumbColor = Color(0xFF7C3AED), activeTrackColor = Color(0xFF7C3AED)),
          modifier = Modifier.fillMaxWidth().height(26.dp)
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("লাইনের ফাঁকা ও অবস্থান (Y):", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569))
          Text("স্পেস ${String.format("%.1f", lineSpacing)}x", fontSize = 10.sp, color = Color(0xFF64748B))
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Slider(
            value = lineSpacing,
            onValueChange = { lineSpacing = it },
            valueRange = 1.0f..2.2f,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF0284C7), activeTrackColor = Color(0xFF0284C7)),
            modifier = Modifier.weight(1f).height(26.dp)
          )
          Slider(
            value = offsetY,
            onValueChange = { offsetY = it },
            valueRange = -520f..520f,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF64748B), activeTrackColor = Color(0xFF64748B)),
            modifier = Modifier.weight(1f).height(26.dp)
          )
        }
      }

      // Alignment Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (!alignCenter) Color(0xFFF5F3FF) else Color(0xFFF8FAFC))
            .border(
              1.dp,
              if (!alignCenter) Color(0xFF7C3AED) else Color(0xFFE2E8F0),
              RoundedCornerShape(8.dp)
            )
            .clickable { alignCenter = false }
            .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.AutoMirrored.Filled.FormatAlignLeft,
            contentDescription = "Align Left",
            tint = if (!alignCenter) Color(0xFF7C3AED) else Color(0xFF64748B),
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            "বাম থেকে",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (!alignCenter) Color(0xFF7C3AED) else Color(0xFF475569)
          )
        }
        Row(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (alignCenter) Color(0xFFF5F3FF) else Color(0xFFF8FAFC))
            .border(
              1.dp,
              if (alignCenter) Color(0xFF7C3AED) else Color(0xFFE2E8F0),
              RoundedCornerShape(8.dp)
            )
            .clickable { alignCenter = true }
            .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.Default.FormatAlignCenter,
            contentDescription = "Align Center",
            tint = if (alignCenter) Color(0xFF7C3AED) else Color(0xFF64748B),
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            "মাঝখানে",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (alignCenter) Color(0xFF7C3AED) else Color(0xFF475569)
          )
        }
      }

      // Action Button
      Button(
        onClick = {
          val finalText = if (text.isNotBlank()) text else selectedFont.sampleText
          onAddText(
            TracingTextConfig(
              text = finalText,
              size = textSize,
              opacity = tracingOpacity,
              fontStyle = selectedFont,
              lineSpacing = lineSpacing,
              alignCenter = alignCenter,
              offsetY = offsetY,
              isOutlineMode = isOutlineMode,
              showBaselineGuide = showBaselineGuide
            )
          )
          onDismiss()
        },
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
      ) {
        Text(
          "✍️ ক্যানভাসে ট্রেসিং গাইড হিসেবে বসান",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}
