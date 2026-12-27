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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatAlignLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FormatAlignCenter
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.VisibilityOff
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.TracingFontStyle
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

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

@OptIn(ExperimentalMaterial3Api::class)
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
  var fontFilter by remember { mutableStateOf("ALL") }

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

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sliderColors = SliderDefaults.colors(
    thumbColor = AkibukiColors.LightPrimary,
    activeTrackColor = AkibukiColors.LightPrimary,
    inactiveTrackColor = AkibukiColors.LightBorder
  )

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
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(AkibukiRadii.Chip)
              .background(AkibukiColors.LightAmberContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              Icons.Default.TextFields,
              contentDescription = "ট্রেসিং লেখা",
              tint = AkibukiColors.LightAmber,
              modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
              text = "ট্রেসিং লেখার গাইড",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "ফন্টে সাজিয়ে হালকা ছায়ার ওপর লিখুন",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(
            Icons.Default.Close,
            contentDescription = "বন্ধ করুন",
            tint = AkibukiColors.LightSecondary
          )
        }
      }

      // Non-Export Guarantee Banner
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Chip)
          .background(AkibukiColors.LightPrimaryContainer)
          .border(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.35f), AkibukiRadii.Chip)
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          Icons.Default.VisibilityOff,
          contentDescription = null,
          tint = AkibukiColors.LightPrimary,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = "ট্রেসিং লেখা এক্সপোর্টে বা ভিডিওতে আসবে না—শুধু আপনার হাতের লেখাটিই থাকবে।",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = AkibukiColors.LightInk
        )
      }

      // Text Input (Auto-switches RTL for Arabic calligraphy fonts)
      CompositionLocalProvider(
        LocalLayoutDirection provides if (selectedFont.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
      ) {
        OutlinedTextField(
          value = text,
          onValueChange = { text = it },
          label = {
            Text(
              if (selectedFont.isRtl) "আরবি লেখা টাইপ করুন" else "বাংলা, আরবি বা ইংরেজি লেখা লিখুন",
              fontFamily = HindSiliguri,
              fontSize = 12.sp
            )
          },
          placeholder = {
            Text(
              if (selectedFont.isRtl) "بسم الله الرحمن الرحيم" else "যেমন: আমার সোনার বাংলা\nঅথবা بسم الله",
              fontFamily = HindSiliguri,
              fontSize = 12.sp
            )
          },
          textStyle = TextStyle(
            fontFamily = selectedFontFamily,
            fontSize = 16.sp,
            textDirection = if (selectedFont.isRtl) TextDirection.Rtl else TextDirection.Content
          ),
          shape = AkibukiRadii.Chip,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary,
            cursorColor = AkibukiColors.LightPrimary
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
          .clip(AkibukiRadii.Chip)
          .background(AkibukiColors.LightSurface)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
          .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalAlignment = if (alignCenter) Alignment.CenterHorizontally else if (selectedFont.isRtl) Alignment.End else Alignment.Start
      ) {
        Text(
          text = "প্রিভিউ (${selectedFont.label}${if (isOutlineMode) " • আউটলাইন" else " • ছাপ"} • ${toBanglaDigits((tracingOpacity * 100).toInt())}%)",
          fontFamily = HindSiliguri,
          fontSize = 11.sp,
          color = AkibukiColors.LightSecondary,
          fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = previewText,
          style = TextStyle(
            fontFamily = selectedFontFamily,
            fontSize = (textSize * 0.26f).coerceIn(18f, 38f).sp,
            lineHeight = ((textSize * 0.26f).coerceIn(18f, 38f) * lineSpacing).sp,
            color = if (isOutlineMode) AkibukiColors.LightSecondary.copy(alpha = (tracingOpacity + 0.15f).coerceIn(0.25f, 0.95f))
            else AkibukiColors.LightInk.copy(alpha = tracingOpacity.coerceIn(0.15f, 0.90f)),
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
          Spacer(modifier = Modifier.height(3.dp))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(1.5.dp)
              .background(AkibukiColors.LightPrimary.copy(alpha = 0.5f))
          )
        }
      }

      // Font Category Filter & Selector Strip
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "ফন্ট স্টাইল",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("ALL" to "সব", "BN" to "বাংলা", "AR" to "আরবি", "EN" to "ইংরেজি").forEach { (key, label) ->
            val active = fontFilter == key
            Box(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 48.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (active) AkibukiColors.LightPrimary else AkibukiColors.LightSurface)
                .border(
                  1.dp,
                  if (active) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  AkibukiRadii.Chip
                )
                .clickable { fontFilter = key },
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                color = if (active) Color.White else AkibukiColors.LightInk
              )
            }
          }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(filteredFonts) { font ->
            val isSelected = selectedFont == font
            val chipFamily = remember(font) { FontFamily(Font(font.fontResId)) }
            Column(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(AkibukiRadii.Chip)
                .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
                .border(
                  width = if (isSelected) 2.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable { selectedFont = font }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Text(
                text = font.sampleText,
                style = TextStyle(
                  fontFamily = chipFamily,
                  fontSize = 15.sp,
                  color = AkibukiColors.LightInk,
                  textDirection = if (font.isRtl) TextDirection.Rtl else TextDirection.Content
                ),
                maxLines = 1
              )
              Text(
                text = "${font.label} • ${font.categoryLabel}",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary
              )
            }
          }
        }
      }

      // Tracing Mode Toggles
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (!isOutlineMode) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
            .border(
              if (!isOutlineMode) 2.dp else 1.dp,
              if (!isOutlineMode) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
              AkibukiRadii.Chip
            )
            .clickable { isOutlineMode = false },
          contentAlignment = Alignment.Center
        ) {
          Text(
            "হালকা ছাপ",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (!isOutlineMode) AkibukiColors.LightPrimary else AkibukiColors.LightInk
          )
        }
        Box(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (isOutlineMode) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
            .border(
              if (isOutlineMode) 2.dp else 1.dp,
              if (isOutlineMode) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
              AkibukiRadii.Chip
            )
            .clickable { isOutlineMode = true },
          contentAlignment = Alignment.Center
        ) {
          Text(
            "ফাঁপা আউটলাইন",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (isOutlineMode) AkibukiColors.LightPrimary else AkibukiColors.LightInk
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .heightIn(min = 48.dp)
          .clip(AkibukiRadii.Chip)
          .background(if (showBaselineGuide) AkibukiColors.LightAmberContainer else AkibukiColors.LightSurface)
          .border(
            if (showBaselineGuide) 2.dp else 1.dp,
            if (showBaselineGuide) AkibukiColors.LightAmber else AkibukiColors.LightBorder,
            AkibukiRadii.Chip
          )
          .clickable { showBaselineGuide = !showBaselineGuide }
          .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.CenterStart
      ) {
        Text(
          text = if (showBaselineGuide) "মাত্রা ও বেসলাইন গাইড চালু আছে" else "মাত্রা ও বেসলাইন গাইড দেখান",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = if (showBaselineGuide) AkibukiColors.LightAmber else AkibukiColors.LightInk
        )
      }

      // Sliders
      Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("লেখার আকার", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightSecondary)
          Text("${toBanglaDigits(textSize.toInt())} পিক্সেল", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightPrimary, fontWeight = FontWeight.Bold)
        }
        Slider(value = textSize, onValueChange = { textSize = it }, valueRange = 40f..220f, colors = sliderColors)
      }

      Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("ছাপের স্পষ্টতা", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightSecondary)
          Text("${toBanglaDigits((tracingOpacity * 100).toInt())}%", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightPrimary, fontWeight = FontWeight.Bold)
        }
        Slider(value = tracingOpacity, onValueChange = { tracingOpacity = it }, valueRange = 0.15f..0.85f, colors = sliderColors)
      }

      Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
          Text("লাইনের ফাঁকা ও অবস্থান", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightSecondary)
          Text("ফাঁকা ${String.format("%.1f", lineSpacing)}x", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightPrimary, fontWeight = FontWeight.Bold)
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Slider(value = lineSpacing, onValueChange = { lineSpacing = it }, valueRange = 1.0f..2.2f, colors = sliderColors, modifier = Modifier.weight(1f))
          Slider(value = offsetY, onValueChange = { offsetY = it }, valueRange = -520f..520f, colors = sliderColors, modifier = Modifier.weight(1f))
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
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (!alignCenter) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
            .border(
              if (!alignCenter) 2.dp else 1.dp,
              if (!alignCenter) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
              AkibukiRadii.Chip
            )
            .clickable { alignCenter = false },
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.AutoMirrored.Filled.FormatAlignLeft,
            contentDescription = "বাম থেকে",
            tint = if (!alignCenter) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            "বাম থেকে",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (!alignCenter) AkibukiColors.LightPrimary else AkibukiColors.LightInk
          )
        }
        Row(
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (alignCenter) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
            .border(
              if (alignCenter) 2.dp else 1.dp,
              if (alignCenter) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
              AkibukiRadii.Chip
            )
            .clickable { alignCenter = true },
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            Icons.Default.FormatAlignCenter,
            contentDescription = "মাঝখানে",
            tint = if (alignCenter) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            "মাঝখানে",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (alignCenter) AkibukiColors.LightPrimary else AkibukiColors.LightInk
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
        colors = ButtonDefaults.buttonColors(
          containerColor = AkibukiColors.LightPrimary,
          contentColor = Color.White
        ),
        shape = AkibukiRadii.Button,
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 48.dp)
      ) {
        Text(
          "ক্যানভাসে ট্রেসিং গাইড হিসেবে বসান",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}
