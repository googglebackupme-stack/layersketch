package com.example.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.LayerAdjustmentParams
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Live-preview Layer / Group Adjustment Sheet ("অ্যাডজাস্টমেন্ট").
 * Reopening shows previously stored values with a one-tap "আগের মতো করুন" reset.
 * All processing runs off the main thread on Dispatchers.Default.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayerAdjustmentSheet(
  layerName: String,
  isGroup: Boolean,
  initialParams: LayerAdjustmentParams,
  previewSourceBitmap: Bitmap?,
  onApply: (LayerAdjustmentParams) -> Unit,
  onDismiss: () -> Unit
) {
  var params by remember { mutableStateOf(initialParams.sanitize()) }
  var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isComputing by remember { mutableStateOf(false) }

  val smallSource = remember(previewSourceBitmap) {
    previewSourceBitmap?.let { LayerAdjustmentEngine.createPreviewBitmap(it, maxDim = 420) }
  }

  LaunchedEffect(params, smallSource) {
    if (smallSource == null) return@LaunchedEffect
    isComputing = true
    delay(45) // Debounce rapid slider drags while keeping preview snappy
    val computed = withContext(Dispatchers.Default) {
      LayerAdjustmentEngine.applyAdjustmentsToBitmap(smallSource, params)
    }
    val old = previewBitmap
    previewBitmap = computed
    if (old != null && old !== smallSource && !old.isRecycled) {
      old.recycle()
    }
    isComputing = false
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    contentColor = AkibukiColors.LightInk,
    shape = AkibukiRadii.SheetTop
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 16.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(AkibukiRadii.Chip)
              .background(AkibukiColors.LightPrimaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(Icons.Default.Tune, contentDescription = null, tint = AkibukiColors.LightPrimary)
          }
          Column {
            Text(
              text = if (isGroup) "গ্রুপ অ্যাডজাস্টমেন্ট" else "লেয়ার অ্যাডজাস্টমেন্ট",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = layerName,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
        }
      }

      Spacer(Modifier.height(10.dp))

      // Live Preview Card with subtle checkerboard indicator for transparency
      Surface(
        color = Color(0xFFEDE8DF),
        shape = AkibukiRadii.Card,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 170.dp)
          .aspectRatio(1.9f, matchHeightConstraintsFirst = true)
      ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
          val bmpToShow = previewBitmap ?: smallSource
          if (bmpToShow != null && !bmpToShow.isRecycled) {
            Image(
              bitmap = bmpToShow.asImageBitmap(),
              contentDescription = "অ্যাডজাস্টমেন্ট প্রিভিউ",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize().padding(8.dp)
            )
          } else {
            Text(
              text = "লাইভ প্রিভিউ প্রস্তুত হচ্ছে...",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
          if (isComputing) {
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AkibukiColors.LightSurface.copy(alpha = 0.85f))
                .padding(6.dp)
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = AkibukiColors.LightPrimary
              )
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))

      // Scrollable controls
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .heightIn(max = 320.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // 1. উজ্জ্বলতা ও কনট্রাস্ট
        AdjustmentGroupCard(title = "উজ্জ্বলতা ও কনট্রাস্ট") {
          AdjustmentSliderRow(
            label = "উজ্জ্বলতা",
            valueText = signedBanglaInt(params.brightness.roundToInt()),
            value = params.brightness,
            range = -100f..100f,
            onChange = { params = params.copy(brightness = it) }
          )
          AdjustmentSliderRow(
            label = "কনট্রাস্ট",
            valueText = signedBanglaInt(params.contrast.roundToInt()),
            value = params.contrast,
            range = -100f..100f,
            onChange = { params = params.copy(contrast = it) }
          )
        }

        // 2. রঙের তাপ ও সম্পৃক্ততা
        AdjustmentGroupCard(title = "রঙের তাপ ও সম্পৃক্ততা") {
          AdjustmentSliderRow(
            label = "রঙ পরিবর্তন (হিউ)",
            valueText = "${signedBanglaInt(params.hueShiftDeg.roundToInt())}°",
            value = params.hueShiftDeg,
            range = -180f..180f,
            onChange = { params = params.copy(hueShiftDeg = it) }
          )
          AdjustmentSliderRow(
            label = "সম্পৃক্ততা",
            valueText = signedBanglaInt(params.saturation.roundToInt()),
            value = params.saturation,
            range = -100f..100f,
            onChange = { params = params.copy(saturation = it) }
          )
        }

        // 3. সাদা-কালো ও উল্টো রঙ
        AdjustmentGroupCard(title = "সাদা-কালো ও উল্টো রঙ") {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "সাদা-কালো",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk
            )
            Switch(
              checked = params.grayscaleEnabled,
              onCheckedChange = { params = params.copy(grayscaleEnabled = it) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AkibukiColors.LightPrimary
              ),
              modifier = Modifier.testTag("adj_grayscale_switch")
            )
          }
          if (params.grayscaleEnabled) {
            AdjustmentSliderRow(
              label = "সাদা-কালো মাত্রা",
              valueText = "${toBanglaDigits((params.grayscaleAmount * 100).roundToInt())}%",
              value = params.grayscaleAmount,
              range = 0f..1f,
              onChange = { params = params.copy(grayscaleAmount = it) }
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "উল্টো রঙ (ইনভার্ট)",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk
            )
            Switch(
              checked = params.invert,
              onCheckedChange = { params = params.copy(invert = it) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AkibukiColors.LightPrimary
              ),
              modifier = Modifier.testTag("adj_invert_switch")
            )
          }
        }

        // 4. ঝাপসা ও তীক্ষ্ণ
        AdjustmentGroupCard(title = "ঝাপসা ও তীক্ষ্ণ") {
          AdjustmentSliderRow(
            label = "ঝাপসা (ব্লার)",
            valueText = "${toBanglaDigits(params.blurRadius.roundToInt())} px",
            value = params.blurRadius,
            range = 0f..20f,
            onChange = { params = params.copy(blurRadius = it) }
          )
          AdjustmentSliderRow(
            label = "তীক্ষ্ণ (শার্পেন)",
            valueText = "${toBanglaDigits((params.sharpenAmount * 100).roundToInt())}%",
            value = params.sharpenAmount,
            range = 0f..1f,
            onChange = { params = params.copy(sharpenAmount = it) }
          )
        }
      }

      Spacer(Modifier.height(12.dp))

      // Action buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
          onClick = { params = LayerAdjustmentParams() },
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("adj_reset_btn")
        ) {
          Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp), tint = AkibukiColors.LightSecondary)
          Spacer(Modifier.width(4.dp))
          Text("আগের মতো করুন", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        }
        Spacer(Modifier.weight(1f))
        OutlinedButton(
          onClick = onDismiss,
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("adj_cancel_btn")
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }
        Button(
          onClick = {
            onApply(params.sanitize())
            onDismiss()
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary, contentColor = Color.White),
          modifier = Modifier.heightIn(min = 48.dp).testTag("adj_apply_btn")
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("প্রয়োগ", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun AdjustmentGroupCard(
  title: String,
  content: @Composable () -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Card)
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Text(
      text = title,
      fontFamily = HindSiliguri,
      fontSize = 12.sp,
      fontWeight = FontWeight.Bold,
      color = AkibukiColors.LightPrimary
    )
    content()
  }
}

@Composable
private fun AdjustmentSliderRow(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onChange: (Float) -> Unit
) {
  Column {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        fontFamily = HindSiliguri,
        fontSize = 13.sp,
        color = AkibukiColors.LightInk
      )
      Text(
        text = valueText,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightPrimary
      )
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

private fun signedBanglaInt(v: Int): String {
  return if (v > 0) "+${toBanglaDigits(v)}" else if (v < 0) "-${toBanglaDigits(-v)}" else "০"
}
