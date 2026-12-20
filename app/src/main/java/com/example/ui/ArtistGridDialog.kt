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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.window.Dialog
import com.example.model.ArtistGridConfig
import com.example.model.GridLineStyle
import com.example.model.ProportionGridType

@Composable
fun ArtistGridDialog(
  currentConfig: ArtistGridConfig,
  onUpdateConfig: (ArtistGridConfig) -> Unit,
  onDismiss: () -> Unit
) {
  // 0 = Writing & Calligraphy Grids, 1 = Art & Portrait Grids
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
      Color(0xFF2563EB) to "নীল",
      Color(0xFF475569) to "স্লেট",
      Color(0xFFDB2777) to "গোলাপি",
      Color(0xFF0F766E) to "টিল",
      Color(0xFF92400E) to "সেপিয়া"
    )
  }

  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .width(350.dp)
        .clip(RoundedCornerShape(16.dp))
        .background(Color.White)
        .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(16.dp))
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
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Default.GridOn,
            contentDescription = "Writing and Proportion Grid",
            tint = Color(0xFF0284C7),
            modifier = Modifier.size(20.dp)
          )
          Column {
            Text(
              text = "লেখালেখি ও আর্ট গ্রিড গাইড",
              fontSize = 14.5.sp,
              fontWeight = FontWeight.Bold,
              color = Color(0xFF0F172A)
            )
            Text(
              text = "সোজা বাংলা/ইংরেজি লেখা ও পোর্ট্রেট অনুপাত",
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

      // Non-Export Safety Notice
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF0FDF4))
          .border(1.dp, Color(0xFFBBF7D0), RoundedCornerShape(8.dp))
          .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Icon(
          Icons.Default.VisibilityOff,
          contentDescription = null,
          tint = Color(0xFF15803D),
          modifier = Modifier.size(14.dp)
        )
        Text(
          text = "এই গ্রিড শুধু লেখার সময় দেখা যাবে—ছবি বা ভিডিও এক্সপোর্টে আসবে না।",
          fontSize = 9.5.sp,
          fontWeight = FontWeight.SemiBold,
          color = Color(0xFF166534)
        )
      }

      // Category Tabs: Writing vs Portrait
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(8.dp))
          .background(Color(0xFFF1F5F9))
          .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        listOf(0 to "✍️ লেখালেখির গ্রিড", 1 to "📐 পোর্ট্রেট গ্রিড").forEach { (idx, label) ->
          val active = selectedTab == idx
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(6.dp))
              .background(if (active) Color.White else Color.Transparent)
              .clickable { selectedTab = idx }
              .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = label,
              fontSize = 11.sp,
              fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
              color = if (active) Color(0xFF0284C7) else Color(0xFF475569)
            )
          }
        }
      }

      // Grid Options List
      val shownGrids = if (selectedTab == 0) writingGrids else portraitGrids
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        shownGrids.forEach { gridType ->
          val isSelected = currentConfig.type == gridType
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(if (isSelected) Color(0xFFEFF6FF) else Color(0xFFF8FAFC))
              .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) Color(0xFF0284C7) else Color(0xFFE2E8F0),
                shape = RoundedCornerShape(8.dp)
              )
              .clickable { onUpdateConfig(currentConfig.copy(type = gridType)) }
              .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(28.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(if (isSelected) Color(0xFF0284C7).copy(alpha = 0.14f) else Color.White),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = gridType.icon,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (isSelected) Color(0xFF0284C7) else Color(0xFF334155)
                )
              }
              Column {
                Text(
                  text = gridType.title,
                  fontSize = 11.5.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) Color(0xFF0284C7) else Color(0xFF1E293B)
                )
                Text(
                  text = gridType.description,
                  fontSize = 9.sp,
                  color = if (isSelected) Color(0xFF0369A1) else Color(0xFF64748B)
                )
              }
            }

            Box(
              modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(if (isSelected) Color(0xFF0284C7) else Color.Transparent)
                .border(1.5.dp, if (isSelected) Color(0xFF0284C7) else Color(0xFFCBD5E1), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              if (isSelected) {
                Box(
                  modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                )
              }
            }
          }
        }
      }

      if (currentConfig.type != ProportionGridType.OFF) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Color(0xFFE2E8F0))
        )

        // Line Color Picker
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(
            text = "গ্রিডের রঙ:",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155)
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            colorOptions.forEach { (color, _) ->
              val selected = currentConfig.color == color
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(color)
                  .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) Color(0xFF0F172A) else Color(0xFFCBD5E1),
                    shape = CircleShape
                  )
                  .clickable { onUpdateConfig(currentConfig.copy(color = color)) },
                contentAlignment = Alignment.Center
              ) {
                if (selected) {
                  Icon(
                    Icons.Default.Check,
                    contentDescription = "Selected Color",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            }
          }
        }

        // Line Style (Dotted / Dashed / Solid)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "রেখার স্টাইল:",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF334155)
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            GridLineStyle.values().forEach { style ->
              val isSelected = currentConfig.lineStyle == style
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(6.dp))
                  .background(if (isSelected) Color(0xFF0284C7) else Color(0xFFF1F5F9))
                  .clickable { onUpdateConfig(currentConfig.copy(lineStyle = style)) }
                  .padding(vertical = 7.dp),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = style.label,
                  fontSize = 8.5.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                  color = if (isSelected) Color.White else Color(0xFF475569)
                )
              }
            }
          }
        }

        // Writing-grid specific controls: Line Spacing & Left Margin
        if (currentConfig.type.isWritingGrid) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("লাইনের ফাঁকা (Line Spacing):", fontSize = 10.5.sp, color = Color(0xFF475569))
              Text(
                "${(currentConfig.lineSpacingScale * 100).toInt()}%",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF0284C7)
              )
            }
            Slider(
              value = currentConfig.lineSpacingScale,
              onValueChange = { onUpdateConfig(currentConfig.copy(lineSpacingScale = it)) },
              valueRange = 0.65f..1.65f,
              colors = SliderDefaults.colors(thumbColor = Color(0xFF0284C7), activeTrackColor = Color(0xFF0284C7)),
              modifier = Modifier.fillMaxWidth().height(26.dp)
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("বাম মার্জিন লাইন (খাতার লাল দাগ)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
              Text("প্রতিটি লাইন একই জায়গা থেকে শুরু করতে", fontSize = 8.5.sp, color = Color(0xFF94A3B8))
            }
            Switch(
              checked = currentConfig.showMarginLine,
              onCheckedChange = { onUpdateConfig(currentConfig.copy(showMarginLine = it)) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF0284C7))
            )
          }
        } else {
          // Portrait grid: Coordinates Toggle
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("সেল লেবেল (A1, B2...)", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
              Text("প্রপোরশন মাপার জন্য কলাম ও রো লেবেল", fontSize = 8.5.sp, color = Color(0xFF94A3B8))
            }
            Switch(
              checked = currentConfig.showCoordinates,
              onCheckedChange = { onUpdateConfig(currentConfig.copy(showCoordinates = it)) },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF0284C7))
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
            Text("গ্রিডের উজ্জ্বলতা (Opacity):", fontSize = 10.5.sp, color = Color(0xFF475569))
            Text("${(currentConfig.opacity * 100).toInt()}%", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
          }
          Slider(
            value = currentConfig.opacity,
            onValueChange = { onUpdateConfig(currentConfig.copy(opacity = it)) },
            valueRange = 0.15f..0.95f,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF0284C7), activeTrackColor = Color(0xFF0284C7)),
            modifier = Modifier.fillMaxWidth().height(26.dp)
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onDismiss,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp)
      ) {
        Text(
          text = if (currentConfig.type == ProportionGridType.OFF) "বন্ধ করুন" else "✓ ক্যানভাসে দেখুন",
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = Color.White
        )
      }
    }
  }
}
