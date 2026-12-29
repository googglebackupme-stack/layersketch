package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ColorLens
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CanvasPresets
import com.example.model.CanvasSize
import com.example.model.PaperColorPresets
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasSizeDialog(
  currentCanvasSize: CanvasSize,
  currentCanvasColor: Color,
  currentBackgroundImage: ImageBitmap?,
  onApplyCanvasConfig: (size: CanvasSize, color: Color, clearBgImage: Boolean) -> Unit,
  onRequestPickBackgroundImage: () -> Unit,
  onDismiss: () -> Unit
) {
  var selectedTab by remember { mutableIntStateOf(0) }
  var selectedSize by remember { mutableStateOf(currentCanvasSize) }
  var selectedColor by remember { mutableStateOf(currentCanvasColor) }
  var isCustom by remember { mutableStateOf(false) }
  var customWidth by remember { mutableStateOf(currentCanvasSize.width.toInt().toString()) }
  var customHeight by remember { mutableStateOf(currentCanvasSize.height.toInt().toString()) }
  var removeBgImage by remember { mutableStateOf(false) }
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
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 12.dp)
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
              Icons.Default.AspectRatio,
              contentDescription = "ক্যানভাস সেটআপ",
              tint = AkibukiColors.LightPrimary
            )
          }
          Text(
            text = "ক্যানভাস সেটআপ ও পটভূমি",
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

      // Tab Navigation: 0 = সাইজ, 1 = রঙ ও ছবি
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Button)
          .background(AkibukiColors.LightSurfaceSoft)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        listOf(0 to "১. ক্যানভাস সাইজ", 1 to "২. রঙ ও ছবি").forEach { (idx, label) ->
          val active = selectedTab == idx
          Box(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (active) AkibukiColors.LightPrimary else Color.Transparent)
              .clickable { selectedTab = idx },
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = label,
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
              color = if (active) Color.White else AkibukiColors.LightInk
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
      ) {
      if (selectedTab == 0) {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 260.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          items(CanvasPresets.ALL) { preset ->
            val isSelected = !isCustom &&
              preset.width == selectedSize.width &&
              preset.height == selectedSize.height

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(AkibukiRadii.Chip)
                .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
                .border(
                  width = if (isSelected) 2.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable {
                  isCustom = false
                  selectedSize = preset
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = preset.name,
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                  color = AkibukiColors.LightInk
                )
                Text(
                  text = preset.description,
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = AkibukiColors.LightSecondary
                )
              }

              if (isSelected) {
                Box(
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(AkibukiColors.LightPrimary),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    Icons.Default.Check,
                    contentDescription = "নির্বাচিত",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Custom Size Input
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          OutlinedTextField(
            value = customWidth,
            onValueChange = {
              customWidth = it.filter { ch -> ch.isDigit() }
              isCustom = true
            },
            label = { Text("প্রস্থ (পিক্সেল)", fontFamily = HindSiliguri, fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            shape = AkibukiRadii.Chip,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = AkibukiColors.LightPrimary,
              focusedLabelColor = AkibukiColors.LightPrimary,
              cursorColor = AkibukiColors.LightPrimary
            ),
            singleLine = true
          )
          OutlinedTextField(
            value = customHeight,
            onValueChange = {
              customHeight = it.filter { ch -> ch.isDigit() }
              isCustom = true
            },
            label = { Text("উচ্চতা (পিক্সেল)", fontFamily = HindSiliguri, fontSize = 12.sp) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
            shape = AkibukiRadii.Chip,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = AkibukiColors.LightPrimary,
              focusedLabelColor = AkibukiColors.LightPrimary,
              cursorColor = AkibukiColors.LightPrimary
            ),
            singleLine = true
          )
        }
      } else {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Default.ColorLens, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
            Text(
              "কাগজের রঙ নির্বাচন করুন",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
          }

          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .heightIn(max = 200.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(PaperColorPresets.ALL) { paperPreset ->
              val isChosen = selectedColor == paperPreset.color
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .clip(AkibukiRadii.Chip)
                  .background(if (isChosen) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
                  .border(
                    width = if (isChosen) 2.dp else 1.dp,
                    color = if (isChosen) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                    shape = AkibukiRadii.Chip
                  )
                  .clickable { selectedColor = paperPreset.color }
                  .padding(horizontal = 12.dp, vertical = 8.dp),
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
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(paperPreset.color)
                      .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                  )
                  Column {
                    Text(
                      paperPreset.name,
                      fontFamily = HindSiliguri,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                      color = AkibukiColors.LightInk
                    )
                    Text(
                      paperPreset.description,
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      color = AkibukiColors.LightSecondary
                    )
                  }
                }
                if (isChosen) {
                  Icon(Icons.Default.Check, contentDescription = "সক্রিয় রঙ", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Default.Image, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
            Text(
              "ক্যানভাস পটভূমি ছবি",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
          }

          if (currentBackgroundImage != null && !removeBgImage) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(AkibukiRadii.Chip)
                .background(AkibukiColors.LightPrimaryContainer)
                .border(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.4f), AkibukiRadii.Chip)
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
              ) {
                Image(
                  bitmap = currentBackgroundImage,
                  contentDescription = "পটভূমি প্রিভিউ",
                  modifier = Modifier
                    .size(40.dp)
                    .clip(AkibukiRadii.Chip),
                  contentScale = ContentScale.Crop
                )
                Text(
                  "পটভূমি ছবি সক্রিয় আছে",
                  fontFamily = HindSiliguri,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = AkibukiColors.LightInk
                )
              }
              OutlinedButton(
                onClick = { removeBgImage = true },
                shape = AkibukiRadii.Chip,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AkibukiColors.RecordRed),
                border = BorderStroke(1.dp, AkibukiColors.RecordRed),
                modifier = Modifier.heightIn(min = 48.dp)
              ) {
                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("সরান", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          } else {
            OutlinedButton(
              onClick = {
                removeBgImage = false
                onRequestPickBackgroundImage()
              },
              shape = AkibukiRadii.Button,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
              colors = ButtonDefaults.outlinedButtonColors(
                containerColor = AkibukiColors.LightSurface,
                contentColor = AkibukiColors.LightPrimary
              ),
              border = BorderStroke(1.dp, AkibukiColors.LightPrimary)
            ) {
              Icon(Icons.Default.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                "গ্যালারি থেকে পটভূমি ছবি যোগ করুন",
                fontFamily = HindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
              )
            }
          }
        }
      }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Sticky Bottom Action Buttons
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightBackground)
          .padding(top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp),
          shape = AkibukiRadii.Button,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder)
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightSecondary)
        }

        Button(
          onClick = {
            val finalSize = if (isCustom) {
              val w = customWidth.toFloatOrNull()?.coerceIn(200f, 6000f) ?: 1080f
              val h = customHeight.toFloatOrNull()?.coerceIn(200f, 6000f) ?: 1080f
              CanvasSize("Custom (${w.toInt()}×${h.toInt()})", w, h, "${w.toInt()} × ${h.toInt()} পিক্সেল")
            } else {
              selectedSize
            }
            onApplyCanvasConfig(finalSize, selectedColor, removeBgImage)
            onDismiss()
          },
          modifier = Modifier
            .weight(1.6f)
            .heightIn(min = 48.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = AkibukiColors.LightPrimary,
            contentColor = Color.White
          ),
          shape = AkibukiRadii.Button
        ) {
          Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("প্রয়োগ করুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
