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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.StabilizerStrength
import com.example.model.SymmetryMode
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SymmetryStabilizerDialog(
  currentSymmetry: SymmetryMode,
  currentStabilizer: StabilizerStrength,
  onSelectSymmetry: (SymmetryMode) -> Unit,
  onSelectStabilizer: (StabilizerStrength) -> Unit,
  onDismiss: () -> Unit
) {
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
      verticalArrangement = Arrangement.spacedBy(16.dp)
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
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = "প্রতিসাম্য ও মসৃণতা",
              tint = AkibukiColors.LightPrimary,
              modifier = Modifier.size(22.dp)
            )
          }
          Text(
            text = "প্রতিসাম্য ও রেখা মসৃণতা",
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

      // SECTION 1: SYMMETRY MIRROR
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "স্মার্ট প্রতিসাম্য আয়না",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        Text(
          text = "মুখ বা নকশার এক পাশে আঁকলে অপর পাশেও সমান নিখুঁত রেখা পড়বে।",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          color = AkibukiColors.LightSecondary,
          lineHeight = 17.sp
        )

        SymmetryMode.values().forEach { mode ->
          val isSelected = mode == currentSymmetry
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
              .clickable { onSelectSymmetry(mode) }
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f)
            ) {
              Text(mode.icon, fontSize = 18.sp)
              Column {
                Text(
                  text = mode.displayName,
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                  color = AkibukiColors.LightInk
                )
                Text(
                  text = mode.description,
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
                Icon(
                  Icons.Default.Check,
                  contentDescription = "নির্বাচিত",
                  tint = Color.White,
                  modifier = Modifier.size(14.dp)
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = AkibukiColors.LightBorder)

      // SECTION 2: STABILIZER / STREAMLINE
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            Icons.Default.Gesture,
            contentDescription = null,
            tint = AkibukiColors.LightPrimary,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = "রেখা মসৃণতা (স্ট্যাবিলাইজার)",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }
        Text(
          text = "আঙুলের কাঁপুনি কমিয়ে সুন্দর ও মসৃণ বাঁক তৈরি করে।",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          color = AkibukiColors.LightSecondary,
          lineHeight = 17.sp
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StabilizerStrength.values().forEach { stab ->
            val isSelected = stab == currentStabilizer
            Column(
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .heightIn(min = 56.dp)
                .clip(AkibukiRadii.Chip)
                .background(if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface)
                .border(
                  width = if (isSelected) 2.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = AkibukiRadii.Chip
                )
                .clickable { onSelectStabilizer(stab) }
                .padding(horizontal = 4.dp, vertical = 8.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              Text(
                text = when (stab) {
                  StabilizerStrength.OFF -> "বন্ধ"
                  StabilizerStrength.LIGHT -> "হালকা"
                  StabilizerStrength.SMOOTH -> "মাঝারি"
                  StabilizerStrength.STREAMLINE -> "মসৃণ"
                },
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else AkibukiColors.LightInk
              )
              Text(
                text = "${toBanglaDigits(stab.levelPercent)}%",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                color = if (isSelected) Color.White.copy(alpha = 0.85f) else AkibukiColors.LightSecondary
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
