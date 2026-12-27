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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ArtistGridConfig
import com.example.model.GridLineStyle
import com.example.model.ProportionGridType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistGridDialog(
  currentConfig: ArtistGridConfig,
  onUpdateConfig: (ArtistGridConfig) -> Unit,
  onDismiss: () -> Unit
) {
  var selectedTab by remember {
    mutableIntStateOf(if (currentConfig.type != ProportionGridType.OFF && !currentConfig.type.isWritingGrid) 1 else 0)
  }

  val writingGrids = remember {
    ProportionGridType.values().filter { it == ProportionGridType.OFF || it.isWritingGrid }
  }
  val portraitGrids = remember {
    ProportionGridType.values().filter { it == ProportionGridType.OFF || !it.isWritingGrid }
  }
  val colorOptions = remember {
    listOf(
      Color(0xFF0E6B4F) to "সবুজ",
      Color(0xFF17352B) to "কালি",
      Color(0xFFD97706) to "অ্যাম্বার",
      Color(0xFF6B7A72) to "ধূসর",
      Color(0xFF92400E) to "সেপিয়া"
    )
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
              .background(AkibukiColors.LightPrimaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Default.GridOn,
              contentDescription = "গ্রিড গাইড",
              tint = AkibukiColors.LightPrimary,
              modifier = Modifier.size(22.dp)
            )
          }
          Column {
            Text(
              text = "লেখালেখি ও আর্ট গ্রিড গাইড",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "সোজা লেখা ও পোর্ট্রেট অনুপাত",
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

      // Non-Export Safety Notice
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
          text = "এই গ্রিড শুধু আঁকার সময় দেখা যাবে—ছবি বা ভিডিও এক্সপোর্টে আসবে না।",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.SemiBold,
          color = AkibukiColors.LightInk
        )
      }

      // Category Tabs: Writing vs Portrait
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Button)
          .background(AkibukiColors.LightSurfaceSoft)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        listOf(0 to "লেখালেখির গ্রিড", 1 to "পোর্ট্রেট গ্রিড").forEach { (idx, label) ->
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

      // Grid Options List
      val shownGrids = if (selectedTab == 0) writingGrids else portraitGrids
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        shownGrids.forEach { gridType ->
          val isSelected = currentConfig.type == gridType
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .heightIn(min = 52.dp)
              .clip(AkibukiRadii.Chip)
              .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
              .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                shape = AkibukiRadii.Chip
              )
              .clickable { onUpdateConfig(currentConfig.copy(type = gridType)) }
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(AkibukiRadii.Chip)
                  .background(if (isSelected) AkibukiColors.LightPrimary.copy(alpha = 0.14f) else AkibukiColors.LightSurfaceSoft),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = gridType.icon,
                  fontSize = 14.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightInk
                )
              }
              Column {
                Text(
                  text = gridType.title,
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                  color = AkibukiColors.LightInk
                )
                Text(
                  text = gridType.description,
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = AkibukiColors.LightSecondary
                )
              }
            }

            Box(
              modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (isSelected) AkibukiColors.LightPrimary else Color.Transparent)
                .border(
                  1.5.dp,
                  if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  CircleShape
                ),
              contentAlignment = Alignment.Center
            ) {
              if (isSelected) {
                Icon(Icons.Default.Check, contentDescription = "নির্বাচিত", tint = Color.White, modifier = Modifier.size(14.dp))
              }
            }
          }
        }
      }

      if (currentConfig.type != ProportionGridType.OFF) {
        HorizontalDivider(color = AkibukiColors.LightBorder)

        // Line Color Picker
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "গ্রিডের রঙ",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            colorOptions.forEach { (color, name) ->
              val selected = currentConfig.color == color
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) AkibukiColors.LightAmber else AkibukiColors.LightBorder,
                    shape = CircleShape
                  )
                  .clickable { onUpdateConfig(currentConfig.copy(color = color)) },
                contentAlignment = Alignment.Center
              ) {
                if (selected) {
                  Icon(
                    Icons.Default.Check,
                    contentDescription = name,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }
        }

        // Line Style
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "রেখার ধরন",
            fontFamily = HindSiliguri,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            GridLineStyle.values().forEach { style ->
              val isSelected = currentConfig.lineStyle == style
              Box(
                modifier = Modifier
                  .weight(1f)
                  .heightIn(min = 48.dp)
                  .clip(AkibukiRadii.Chip)
                  .background(if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface)
                  .border(
                    1.dp,
                    if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                    AkibukiRadii.Chip
                  )
                  .clickable { onUpdateConfig(currentConfig.copy(lineStyle = style)) }
                  .padding(horizontal = 4.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = style.label,
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) Color.White else AkibukiColors.LightInk,
                  maxLines = 1
                )
              }
            }
          }
        }

        if (currentConfig.type.isWritingGrid) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("লাইনের দূরত্ব", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
              Text(
                "${toBanglaDigits((currentConfig.lineSpacingScale * 100).toInt())}%",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightPrimary
              )
            }
            Slider(
              value = currentConfig.lineSpacingScale,
              onValueChange = { onUpdateConfig(currentConfig.copy(lineSpacingScale = it)) },
              valueRange = 0.65f..1.65f,
              colors = sliderColors,
              modifier = Modifier.fillMaxWidth()
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("বাম মার্জিন রেখা", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
              Text("প্রতিটি লাইন একই জায়গা থেকে শুরু করতে", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
            }
            Switch(
              checked = currentConfig.showMarginLine,
              onCheckedChange = { onUpdateConfig(currentConfig.copy(showMarginLine = it)) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AkibukiColors.LightPrimary,
                uncheckedTrackColor = AkibukiColors.LightSurfaceSoft,
                uncheckedBorderColor = AkibukiColors.LightBorder
              )
            )
          }
        } else {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("ঘরের চিহ্ন (A1, B2...)", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
              Text("অনুপাত মাপার জন্য সারি ও কলাম চিহ্ন", fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
            }
            Switch(
              checked = currentConfig.showCoordinates,
              onCheckedChange = { onUpdateConfig(currentConfig.copy(showCoordinates = it)) },
              colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AkibukiColors.LightPrimary,
                uncheckedTrackColor = AkibukiColors.LightSurfaceSoft,
                uncheckedBorderColor = AkibukiColors.LightBorder
              )
            )
          }
        }

        // Opacity Slider
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("গ্রিডের স্পষ্টতা", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
            Text(
              "${toBanglaDigits((currentConfig.opacity * 100).toInt())}%",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary
            )
          }
          Slider(
            value = currentConfig.opacity,
            onValueChange = { onUpdateConfig(currentConfig.copy(opacity = it)) },
            valueRange = 0.15f..0.95f,
            colors = sliderColors,
            modifier = Modifier.fillMaxWidth()
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onDismiss,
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
          text = if (currentConfig.type == ProportionGridType.OFF) "বন্ধ করুন" else "ক্যানভাসে দেখুন",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}
