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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.PanoramaFishEye
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ShapeType
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddShapeDialog(
  onSelectShape: (ShapeType) -> Unit,
  onDismiss: () -> Unit
) {
  var selectedType by remember { mutableStateOf(ShapeType.RECTANGLE) }

  val shapes = listOf(
    Triple("আয়তক্ষেত্র", Icons.Default.CropSquare, ShapeType.RECTANGLE),
    Triple("বৃত্ত", Icons.Default.PanoramaFishEye, ShapeType.CIRCLE),
    Triple("গোল কোণা", Icons.Default.RoundedCorner, ShapeType.ROUNDED_RECT),
    Triple("তারা", Icons.Default.StarOutline, ShapeType.STAR),
    Triple("সোজা রেখা", Icons.Default.Straighten, ShapeType.LINE)
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 12.dp, bottom = 4.dp)
          .width(40.dp)
          .height(4.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(AkibukiColors.LightBorder)
      )
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(Icons.Default.Category, contentDescription = null, tint = AkibukiColors.LightPrimary)
          Text(
            text = "শেপ যোগ করুন",
            fontFamily = HindSiliguri,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }
      }

      shapes.forEach { (name, icon, type) ->
        val isSelected = selectedType == type
        Surface(
          onClick = { selectedType = type },
          shape = AkibukiRadii.Button,
          color = if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(
              imageVector = icon,
              contentDescription = name,
              tint = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
              modifier = Modifier.size(22.dp)
            )
            Text(
              text = name,
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
              color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
              modifier = Modifier.weight(1f)
            )
            if (isSelected) {
              Icon(
                imageVector = Icons.Default.Check,
                contentDescription = "নির্বাচিত",
                tint = AkibukiColors.LightPrimary,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Button(
        onClick = {
          onSelectShape(selectedType)
          onDismiss()
        },
        modifier = Modifier.fillMaxWidth().height(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
        shape = AkibukiRadii.Button
      ) {
        Text(
          text = "ক্যানভাসে যোগ করুন",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}
