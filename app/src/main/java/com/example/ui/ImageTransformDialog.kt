package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Layer
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageTransformDialog(
  layer: Layer,
  paperWidth: Float,
  paperHeight: Float,
  onUpdateTransform: (offsetX: Float, offsetY: Float, scale: Float, rotation: Float) -> Unit,
  onDismiss: () -> Unit
) {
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
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 16.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(44.dp)
              .clip(AkibukiRadii.Chip)
              .background(AkibukiColors.LightPrimaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              Icons.Default.Transform,
              contentDescription = "ছবি সাজান",
              tint = AkibukiColors.LightPrimary
            )
          }
          Text(
            text = "ছবির আকার ও অবস্থান",
            fontFamily = HindSiliguri,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(
            Icons.Default.Close,
            contentDescription = "বন্ধ করুন",
            tint = AkibukiColors.LightSecondary
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
          .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
      // 1. Scale
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("ছবির আকার", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        Text("${toBanglaDigits((layer.imageScale * 100).toInt())}%", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
      }
      Slider(
        value = layer.imageScale,
        onValueChange = { onUpdateTransform(layer.imageOffsetX, layer.imageOffsetY, it, layer.imageRotation) },
        valueRange = 0.15f..3.0f,
        colors = sliderColors,
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(8.dp))

      // 2. Position X
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("বামে–ডানে অবস্থান", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        Text("${toBanglaDigits(layer.imageOffsetX.toInt())} পিক্সেল", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
      }
      Slider(
        value = layer.imageOffsetX,
        onValueChange = { onUpdateTransform(it, layer.imageOffsetY, layer.imageScale, layer.imageRotation) },
        valueRange = -paperWidth / 1.5f..paperWidth / 1.5f,
        colors = sliderColors,
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(8.dp))

      // 3. Position Y
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("উপরে–নিচে অবস্থান", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        Text("${toBanglaDigits(layer.imageOffsetY.toInt())} পিক্সেল", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
      }
      Slider(
        value = layer.imageOffsetY,
        onValueChange = { onUpdateTransform(layer.imageOffsetX, it, layer.imageScale, layer.imageRotation) },
        valueRange = -paperHeight / 1.5f..paperHeight / 1.5f,
        colors = sliderColors,
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(8.dp))

      // 4. Rotation
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("ঘোরানো", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
        Text("${toBanglaDigits(layer.imageRotation.toInt())}°", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
      }
      Slider(
        value = layer.imageRotation,
        onValueChange = { onUpdateTransform(layer.imageOffsetX, layer.imageOffsetY, layer.imageScale, it) },
        valueRange = -180f..180f,
        colors = sliderColors,
        modifier = Modifier.fillMaxWidth()
      )

      }

      Spacer(modifier = Modifier.height(10.dp))

      // Sticky Preset Quick Actions: Reset / Fit / Done
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightBackground)
          .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedButton(
          onClick = { onUpdateTransform(0f, 0f, 1.0f, 0f) },
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder)
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = AkibukiColors.LightInk)
          Spacer(modifier = Modifier.width(4.dp))
          Text("রিসেট", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightInk)
        }

        OutlinedButton(
          onClick = {
            val scale = (paperWidth / (layer.imageOriginalWidth.takeIf { it > 0 } ?: paperWidth)).coerceAtMost(
              paperHeight / (layer.imageOriginalHeight.takeIf { it > 0 } ?: paperHeight)
            )
            onUpdateTransform(0f, 0f, scale, 0f)
          },
          modifier = Modifier
            .weight(1.2f)
            .heightIn(min = 48.dp),
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightPrimary)
        ) {
          Icon(Icons.Default.CropFree, contentDescription = null, modifier = Modifier.size(16.dp), tint = AkibukiColors.LightPrimary)
          Spacer(modifier = Modifier.width(4.dp))
          Text("ফিট", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightPrimary)
        }

        Button(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1.1f)
            .heightIn(min = 48.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = AkibukiColors.LightPrimary,
            contentColor = Color.White
          ),
          shape = AkibukiRadii.Button
        ) {
          Text("সম্পন্ন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
