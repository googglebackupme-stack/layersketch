package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Texture
import androidx.compose.material.icons.filled.Transform
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.LinearScale
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.example.model.ActiveCanvasTool
import com.example.model.GuideType
import com.example.model.StabilizerStrength
import com.example.model.SymmetryMode
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.roundToInt

private val StudioCuratedSwatches = listOf(
  Color(0xFF17352B),
  Color(0xFF1B222C),
  Color(0xFF0E6B4F),
  Color(0xFF2FA37C),
  Color(0xFFD97706),
  Color(0xFFB45309),
  Color(0xFF7C3E22),
  Color(0xFF4A3728),
  Color(0xFFDC2626),
  Color(0xFF991B1B),
  Color(0xFF52525B),
  Color(0xFFFAF6EF),
  Color(0xFFFFFFFF)
)

@Composable
private fun SheetHandle() {
  Box(
    modifier = Modifier
      .padding(top = 12.dp, bottom = 4.dp)
      .width(40.dp)
      .height(4.dp)
      .clip(RoundedCornerShape(2.dp))
      .background(AkibukiColors.LightBorder)
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorQuickSheet(
  currentColor: Color,
  recentColors: List<Color>,
  isEyedropperActive: Boolean,
  onSelectColor: (Color) -> Unit,
  onToggleEyedropper: () -> Unit,
  onOpenFullColorWheel: () -> Unit,
  onDismiss: () -> Unit,
  // Phase 3A: Palettes, image color extraction & color harmonies
  palettes: List<com.example.model.ColorPalette> = ColorPaletteManager.BUILT_IN_PALETTES,
  onUpdatePalettes: (List<com.example.model.ColorPalette>) -> Unit = {},
  extractableSources: List<ExtractableImageSource> = emptyList()
) {
  var activeTab by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
  val tabs = listOf("রঙ", "আমার প্যালেট", "ছবি থেকে", "রঙের মিল")

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = { SheetHandle() }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "রঙ ও প্যালেট",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(currentColor)
              .border(1.5.dp, AkibukiColors.LightBorder, CircleShape)
          )
          Text(
            text = ColorPaletteManager.formatHex(currentColor.toArgb()),
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.LightSecondary
          )
        }
      }

      // 4-tab switcher
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(tabs.size) { index ->
          val selected = index == activeTab
          Surface(
            onClick = { activeTab = index },
            shape = RoundedCornerShape(18.dp),
            color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
            border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
            modifier = Modifier.height(48.dp).testTag("color_sheet_tab_$index")
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
              Text(
                text = tabs[index],
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else AkibukiColors.LightInk,
                maxLines = 1
              )
            }
          }
        }
      }

      when (activeTab) {
        1 -> {
          MyPalettesTabContent(
            currentColor = currentColor,
            palettes = palettes,
            onUpdatePalettes = onUpdatePalettes,
            onSelectColor = onSelectColor,
            onDismissSheet = onDismiss
          )
          return@Column
        }
        2 -> {
          ExtractFromImageTabContent(
            availableSources = extractableSources,
            palettes = palettes,
            onUpdatePalettes = onUpdatePalettes,
            onSelectColor = onSelectColor,
            onDismissSheet = onDismiss
          )
          return@Column
        }
        3 -> {
          ColorHarmonyTabContent(
            currentColor = currentColor,
            palettes = palettes,
            onUpdatePalettes = onUpdatePalettes,
            onSelectColor = onSelectColor,
            onDismissSheet = onDismiss
          )
          return@Column
        }
      }

      if (recentColors.isNotEmpty()) {
        Text(
          text = "সাম্প্রতিক রঙ",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightSecondary
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          items(recentColors) { color ->
            val selected = color.toArgb() == currentColor.toArgb()
            Box(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(
                  width = if (selected) 3.dp else 1.dp,
                  color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(color)
                .clickable {
                  onSelectColor(color)
                  onDismiss()
                }
            )
          }
        }
      }

      Text(
        text = "স্টুডিও রঙ",
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightSecondary
      )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(StudioCuratedSwatches) { color ->
          val selected = color.toArgb() == currentColor.toArgb()
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .border(
                width = if (selected) 3.dp else 1.dp,
                color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                shape = CircleShape
              )
              .padding(4.dp)
              .clip(CircleShape)
              .background(color)
              .clickable {
                onSelectColor(color)
                onDismiss()
              }
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = {
            onToggleEyedropper()
            onDismiss()
          },
          shape = AkibukiRadii.Button,
          border = BorderStroke(
            width = 1.dp,
            color = if (isEyedropperActive) AkibukiColors.LightPrimary else AkibukiColors.LightBorder
          ),
          modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_eyedropper_btn")
        ) {
          Icon(
            imageVector = Icons.Default.Colorize,
            contentDescription = null,
            tint = if (isEyedropperActive) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = if (isEyedropperActive) "পিকার চালু" else "রঙ পিকার",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
        }

        Button(
          onClick = {
            onDismiss()
            onOpenFullColorWheel()
          },
          shape = AkibukiRadii.Button,
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          modifier = Modifier.weight(1f).height(48.dp).testTag("sheet_color_wheel_btn")
        ) {
          Box(
            modifier = Modifier
              .size(18.dp)
              .clip(CircleShape)
              .background(
                Brush.sweepGradient(
                  listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                )
              )
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text = "রঙের চাকা",
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SizeQuickSheet(
  brushSize: Float,
  brushOpacity: Float,
  stabilizerStrength: StabilizerStrength,
  onUpdateSize: (Float) -> Unit,
  onUpdateOpacity: (Float) -> Unit,
  onUpdateStabilizer: (StabilizerStrength) -> Unit,
  onDismiss: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = { SheetHandle() }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "আকার, স্বচ্ছতা ও স্মুথনেস",
        fontFamily = HindSiliguri,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )

      SheetSliderCard(
        label = "আকার (সাইজ)",
        valueText = toBanglaDigits(brushSize.roundToInt()),
        value = brushSize,
        range = 1f..48f,
        onValueChange = onUpdateSize
      )

      SheetSliderCard(
        label = "স্বচ্ছতা (অপ্যাসিটি)",
        valueText = "${toBanglaDigits((brushOpacity * 100).roundToInt())}%",
        value = brushOpacity,
        range = 0.08f..1f,
        onValueChange = onUpdateOpacity
      )

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(AkibukiRadii.Card)
          .background(AkibukiColors.LightSurface)
          .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "স্মুথ স্ট্রোক",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = AkibukiColors.LightInk
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StabilizerStrength.values().forEach { strength ->
            val selected = strength == stabilizerStrength
            Surface(
              onClick = { onUpdateStabilizer(strength) },
              shape = RoundedCornerShape(12.dp),
              color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
              modifier = Modifier.weight(1f).height(48.dp)
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                  text = when (strength) {
                    StabilizerStrength.OFF -> "বন্ধ"
                    StabilizerStrength.LIGHT -> "হালকা"
                    StabilizerStrength.SMOOTH -> "মাঝারি"
                    StabilizerStrength.STREAMLINE -> "মসৃণ"
                  },
                  fontFamily = HindSiliguri,
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) Color.White else AkibukiColors.LightInk,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EraserQuickSheet(
  brushSize: Float,
  onUpdateSize: (Float) -> Unit,
  onOpenClearLayerConfirm: () -> Unit,
  onDismiss: () -> Unit
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = { SheetHandle() }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        text = "মুছনি সেটিংস",
        fontFamily = HindSiliguri,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )

      SheetSliderCard(
        label = "মুছনির আকার",
        valueText = toBanglaDigits(brushSize.roundToInt()),
        value = brushSize,
        range = 4f..60f,
        onValueChange = onUpdateSize
      )

      OutlinedButton(
        onClick = {
          onDismiss()
          onOpenClearLayerConfirm()
        },
        shape = AkibukiRadii.Button,
        border = BorderStroke(1.dp, AkibukiColors.RecordRed),
        modifier = Modifier.fillMaxWidth().height(48.dp)
      ) {
        Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = AkibukiColors.RecordRed)
        Spacer(Modifier.width(8.dp))
        Text(
          text = "বর্তমান লেয়ার পরিষ্কার করুন",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.RecordRed
        )
      }
    }
  }
}

@Composable
private fun SheetSliderCard(
  label: String,
  valueText: String,
  value: Float,
  range: ClosedFloatingPointRange<Float>,
  onValueChange: (Float) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Card)
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
      .padding(horizontal = 16.dp, vertical = 10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = label,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.LightInk
      )
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(8.dp))
          .background(AkibukiColors.LightPrimaryContainer)
          .padding(horizontal = 10.dp, vertical = 2.dp)
      ) {
        Text(
          text = valueText,
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightPrimary
        )
      }
    }
    Slider(
      value = value.coerceIn(range.start, range.endInclusive),
      onValueChange = onValueChange,
      valueRange = range,
      colors = SliderDefaults.colors(
        thumbColor = AkibukiColors.LightPrimary,
        activeTrackColor = AkibukiColors.LightPrimary,
        inactiveTrackColor = AkibukiColors.LightSurfaceSoft
      )
    )
  }
}

private data class MoreActionTile(
  val label: String,
  val icon: ImageVector,
  val isActive: Boolean = false,
  val isDestructive: Boolean = false,
  val onClick: () -> Unit,
  val tag: String,
  val id: String = tag
)

/**
 * Grouped "আরও" bottom sheet replacing the cluttered top bar & ToolsMenuDialog.
 * Organized into the exact 4 required Bangla headings so every existing feature stays within 2 taps.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MoreToolsBottomSheet(
  isPanMode: Boolean,
  isCanvasFlipped: Boolean,
  isSelectionActive: Boolean,
  isGridActive: Boolean,
  symmetryMode: SymmetryMode,
  isTracingTextActive: Boolean,
  hasActiveImageLayer: Boolean,
  onSelectBlend: () -> Unit,
  onAddShape: () -> Unit,
  onAddTracingText: () -> Unit,
  onToggleSelection: () -> Unit,
  onOpenPaperTexture: () -> Unit,
  onOpenGrid: () -> Unit,
  onOpenSymmetry: () -> Unit,
  onOpenCanvasSetup: () -> Unit,
  onTogglePanMode: () -> Unit,
  onFitCanvas: () -> Unit,
  onToggleFlip: () -> Unit,
  onAddPhoto: () -> Unit,
  onTransformPhoto: () -> Unit,
  onSaveDraftNow: () -> Unit,
  onSavePng: () -> Unit,
  onOpenDraftGallery: () -> Unit,
  onOpenUndoHistory: () -> Unit,
  onOpenCreatorStudio: () -> Unit,
  onResetCanvas: () -> Unit,
  onClearLayer: () -> Unit,
  onDismiss: () -> Unit,
  // Phase 1: Fill tools, precision guides & predictive stroke
  activeCanvasTool: ActiveCanvasTool = ActiveCanvasTool.BRUSH,
  activeGuideType: GuideType = GuideType.NONE,
  predictiveStrokeEnabled: Boolean = true,
  onSelectFillTool: (ActiveCanvasTool) -> Unit = {},
  onOpenFloodFillSettings: () -> Unit = {},
  onOpenGradientSettings: () -> Unit = {},
  onSelectGuideType: (GuideType) -> Unit = {},
  onTogglePredictiveStroke: (Boolean) -> Unit = {},
  // Phase 2: Canvas crop, resize & offline paper sketch scanner
  onOpenCanvasCrop: () -> Unit = {},
  onOpenCanvasResize: () -> Unit = {},
  onOpenSketchScanner: () -> Unit = {},
  // Phase 3: File export & pinned favorite actions (max 6)
  onOpenExportMenu: () -> Unit = {},
  pinnedToolIds: List<String> = emptyList(),
  onTogglePinTool: (String) -> Unit = {},
  // Recording history (Takes)
  onOpenTakes: () -> Unit = {}
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop,
    dragHandle = { SheetHandle() }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp)
        .navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "আরও সরঞ্জাম",
          fontFamily = HindSiliguri,
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }
      }

      val drawItems = listOf(
        MoreActionTile(
          label = "ডাস্টার মুছনি",
          icon = Icons.Default.AutoFixHigh,
          isActive = activeCanvasTool == ActiveCanvasTool.VISIBLE_ERASER,
          onClick = { onDismiss(); onSelectFillTool(ActiveCanvasTool.VISIBLE_ERASER) },
          tag = "more_visible_eraser"
        ),
        MoreActionTile("ব্লেন্ড", Icons.Default.WaterDrop, onClick = { onDismiss(); onSelectBlend() }, tag = "more_blend"),
        MoreActionTile("শেপ", Icons.Default.Category, onClick = { onDismiss(); onAddShape() }, tag = "more_shape"),
        MoreActionTile("লেখা/ট্রেসিং", Icons.Default.TextFields, isActive = isTracingTextActive, onClick = { onDismiss(); onAddTracingText() }, tag = "more_text"),
        MoreActionTile("সিলেকশন", Icons.Default.Gesture, isActive = isSelectionActive, onClick = { onDismiss(); onToggleSelection() }, tag = "more_selection"),
        MoreActionTile("ইতিহাস", Icons.Default.History, onClick = { onDismiss(); onOpenUndoHistory() }, tag = "more_history"),
        MoreActionTile("রেকর্ডিং", Icons.Default.VideoLibrary, onClick = { onDismiss(); onOpenTakes() }, tag = "more_takes")
      )
      val fillItems = listOf(
        MoreActionTile(
          label = "বালতি ভরাট",
          icon = Icons.Default.FormatColorFill,
          isActive = activeCanvasTool == ActiveCanvasTool.FLOOD_FILL,
          onClick = { onDismiss(); onSelectFillTool(ActiveCanvasTool.FLOOD_FILL) },
          tag = "more_flood_fill"
        ),
        MoreActionTile(
          label = "ল্যাসো ভরাট",
          icon = Icons.Default.Gesture,
          isActive = activeCanvasTool == ActiveCanvasTool.LASSO_FILL,
          onClick = { onDismiss(); onSelectFillTool(ActiveCanvasTool.LASSO_FILL) },
          tag = "more_lasso_fill"
        ),
        MoreActionTile(
          label = "গ্রেডিয়েন্ট",
          icon = Icons.Default.Gradient,
          isActive = activeCanvasTool == ActiveCanvasTool.GRADIENT_FILL,
          onClick = { onDismiss(); onSelectFillTool(ActiveCanvasTool.GRADIENT_FILL) },
          tag = "more_gradient_fill"
        ),
        MoreActionTile(
          label = "বালতি সেটিংস",
          icon = Icons.Default.Tune,
          onClick = { onDismiss(); onOpenFloodFillSettings() },
          tag = "more_flood_settings"
        ),
        MoreActionTile(
          label = "গ্রেডিয়েন্ট সেটিংস",
          icon = Icons.Default.Palette,
          onClick = { onDismiss(); onOpenGradientSettings() },
          tag = "more_grad_settings"
        )
      )
      val guideItems = listOf(
        MoreActionTile("সোজা রুলার", Icons.Default.Straighten, isActive = activeGuideType == GuideType.STRAIGHT_RULER, onClick = { onDismiss(); onSelectGuideType(GuideType.STRAIGHT_RULER) }, tag = "more_guide_straight"),
        MoreActionTile("বৃত্ত রুলার", Icons.Default.RadioButtonUnchecked, isActive = activeGuideType == GuideType.CIRCLE, onClick = { onDismiss(); onSelectGuideType(GuideType.CIRCLE) }, tag = "more_guide_circle"),
        MoreActionTile("উপবৃত্ত", Icons.Default.Circle, isActive = activeGuideType == GuideType.ELLIPSE, onClick = { onDismiss(); onSelectGuideType(GuideType.ELLIPSE) }, tag = "more_guide_ellipse"),
        MoreActionTile("বক্র রুলার", Icons.Default.LinearScale, isActive = activeGuideType == GuideType.CURVE_BEZIER, onClick = { onDismiss(); onSelectGuideType(GuideType.CURVE_BEZIER) }, tag = "more_guide_bezier"),
        MoreActionTile("১-পয়েন্ট", Icons.Default.Architecture, isActive = activeGuideType == GuideType.PERSPECTIVE_1PT, onClick = { onDismiss(); onSelectGuideType(GuideType.PERSPECTIVE_1PT) }, tag = "more_guide_p1"),
        MoreActionTile("২-পয়েন্ট", Icons.Default.ViewQuilt, isActive = activeGuideType == GuideType.PERSPECTIVE_2PT, onClick = { onDismiss(); onSelectGuideType(GuideType.PERSPECTIVE_2PT) }, tag = "more_guide_p2"),
        MoreActionTile("৩-পয়েন্ট", Icons.Default.BorderOuter, isActive = activeGuideType == GuideType.PERSPECTIVE_3PT, onClick = { onDismiss(); onSelectGuideType(GuideType.PERSPECTIVE_3PT) }, tag = "more_guide_p3"),
        MoreActionTile("মুক্ত সিমেট্রি", Icons.Default.Flip, isActive = activeGuideType == GuideType.FREE_SYMMETRY, onClick = { onDismiss(); onSelectGuideType(GuideType.FREE_SYMMETRY) }, tag = "more_guide_freesym"),
        MoreActionTile("গাইড বন্ধ", Icons.Default.Close, isActive = false, onClick = { onDismiss(); onSelectGuideType(GuideType.NONE) }, tag = "more_guide_off")
      )
      val paperGuideItems = listOf(
        MoreActionTile("পেপার ও ফ্রেম", Icons.Default.Texture, onClick = { onDismiss(); onOpenPaperTexture() }, tag = "more_paper"),
        MoreActionTile("গ্রিড", Icons.Default.GridOn, isActive = isGridActive, onClick = { onDismiss(); onOpenGrid() }, tag = "more_grid"),
        MoreActionTile("সিমেট্রি", Icons.Default.AutoFixHigh, isActive = symmetryMode != SymmetryMode.OFF, onClick = { onDismiss(); onOpenSymmetry() }, tag = "more_symmetry"),
        MoreActionTile("কাগজ স্ক্যান", Icons.Default.DocumentScanner, onClick = { onDismiss(); onOpenSketchScanner() }, tag = "more_scan_sketch"),
        MoreActionTile("ভিডিও স্টুডিও", Icons.Default.VideoLibrary, onClick = { onDismiss(); onOpenCreatorStudio() }, tag = "more_creator")
      )
      val canvasItems = listOf(
        MoreActionTile("ক্যানভাস কাটুন", Icons.Default.Crop, onClick = { onDismiss(); onOpenCanvasCrop() }, tag = "more_canvas_crop"),
        MoreActionTile("ক্যানভাসের সাইজ", Icons.Default.AspectRatio, onClick = { onDismiss(); onOpenCanvasResize() }, tag = "more_canvas_resize"),
        MoreActionTile("সেটআপ ও রঙ", Icons.Default.Palette, onClick = { onDismiss(); onOpenCanvasSetup() }, tag = "more_canvas_size")
      )
      val viewItems = buildList {
        add(MoreActionTile("মুভ/প্যান", Icons.Default.PanTool, isActive = isPanMode, onClick = { onDismiss(); onTogglePanMode() }, tag = "more_pan"))
        add(MoreActionTile("ক্যানভাস ফিট", Icons.Default.CropFree, onClick = { onDismiss(); onFitCanvas() }, tag = "more_fit"))
        add(MoreActionTile("উল্টানো/ফ্লিপ", Icons.Default.Flip, isActive = isCanvasFlipped, onClick = { onDismiss(); onToggleFlip() }, tag = "more_flip"))
        add(MoreActionTile("ছবি যোগ", Icons.Default.AddPhotoAlternate, onClick = { onDismiss(); onAddPhoto() }, tag = "more_add_photo"))
        if (hasActiveImageLayer) {
          add(MoreActionTile("ছবি সাইজ/মুভ", Icons.Default.OpenWith, onClick = { onDismiss(); onTransformPhoto() }, tag = "more_transform_photo"))
        }
      }
      val saveItems = listOf(
        MoreActionTile("ড্রাফট সেভ", Icons.Default.Save, onClick = { onDismiss(); onSaveDraftNow() }, tag = "more_save_draft"),
        MoreActionTile("ছবি সেভ", Icons.Default.SaveAlt, onClick = { onDismiss(); onSavePng() }, tag = "more_save_png"),
        MoreActionTile("রপ্তানি করুন", Icons.Default.IosShare, onClick = { onDismiss(); onOpenExportMenu() }, tag = "more_export_menu"),
        MoreActionTile("ড্রাফট গ্যালারি", Icons.Default.FolderOpen, onClick = { onDismiss(); onOpenDraftGallery() }, tag = "more_draft_gallery"),
        MoreActionTile("লেয়ার মুছুন", Icons.Default.DeleteSweep, isDestructive = true, onClick = { onDismiss(); onClearLayer() }, tag = "more_clear_layer"),
        MoreActionTile("রিসেট", Icons.Default.RestartAlt, isDestructive = true, onClick = { onDismiss(); onResetCanvas() }, tag = "more_reset")
      )

      val pinnedSet = pinnedToolIds.take(6).toSet()
      val allTilesById = (drawItems + fillItems + guideItems + paperGuideItems + canvasItems + viewItems + saveItems)
        .associateBy { it.id }
      val pinnedTiles = pinnedToolIds.take(6).mapNotNull { allTilesById[it] }

      // Pinned "প্রিয় টুল" row at top
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
              imageVector = Icons.Default.PushPin,
              contentDescription = null,
              tint = AkibukiColors.LightPrimary,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = "প্রিয় টুল (${pinnedTiles.size}/৬)",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
          }
          Text(
            text = "পিন/আনপিন করতে দীর্ঘ চেপে ধরুন",
            fontFamily = HindSiliguri,
            fontSize = 10.sp,
            color = AkibukiColors.LightSecondary
          )
        }
        if (pinnedTiles.isNotEmpty()) {
          MoreGroupSection(
            title = "",
            items = pinnedTiles,
            pinnedIds = pinnedSet,
            onTogglePinTool = onTogglePinTool
          )
        }
      }

      // Group 1: আঁকার সরঞ্জাম
      MoreGroupSection(title = "আঁকার সরঞ্জাম", items = drawItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)

      // Group 1b: রঙ ভরাট (Phase 1 Fill Tools)
      MoreGroupSection(title = "রঙ ভরাট", items = fillItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)

      // Group 1c: গাইড ও নিখুঁত আকার (Phase 1 Precision Guides + Predictive Stroke)
      MoreGroupSection(title = "গাইড", items = guideItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)

      Surface(
        color = AkibukiColors.LightSurface,
        shape = AkibukiRadii.Card,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Icon(
              imageVector = Icons.Default.AutoAwesome,
              contentDescription = null,
              tint = AkibukiColors.LightAmber,
              modifier = Modifier.size(20.dp)
            )
            Column {
              Text(
                text = "নিখুঁত আকার",
                fontFamily = HindSiliguri,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightInk
              )
              Text(
                text = "রাফ রেখা, বৃত্ত, ত্রিভুজ বা চতুর্ভুজ নিজে থেকেই সোজা হবে",
                fontFamily = HindSiliguri,
                fontSize = 11.sp,
                color = AkibukiColors.LightSecondary
              )
            }
          }
          Switch(
            checked = predictiveStrokeEnabled,
            onCheckedChange = onTogglePredictiveStroke,
            colors = SwitchDefaults.colors(
              checkedThumbColor = Color.White,
              checkedTrackColor = AkibukiColors.LightPrimary
            ),
            modifier = Modifier.testTag("more_predictive_stroke_switch")
          )
        }
      }

      // Group 2: কাগজ ও গাইড
      MoreGroupSection(title = "কাগজ ও গাইড", items = paperGuideItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)

      // Group 2b: ক্যানভাস (Phase 2 Crop & Resize)
      MoreGroupSection(title = "ক্যানভাস", items = canvasItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)

      // Group 3: দেখা ও সাজানো
      MoreGroupSection(title = "দেখা ও সাজানো", items = viewItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)

      // Group 4: সংরক্ষণ
      MoreGroupSection(title = "সংরক্ষণ", items = saveItems, pinnedIds = pinnedSet, onTogglePinTool = onTogglePinTool)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun MoreGroupSection(
  title: String,
  items: List<MoreActionTile>,
  pinnedIds: Set<String> = emptySet(),
  onTogglePinTool: (String) -> Unit = {}
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (title.isNotBlank()) {
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
    }
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      maxItemsInEachRow = 3
    ) {
      items.forEach { item ->
        val isPinned = item.id in pinnedIds
        val bg = when {
          item.isDestructive -> AkibukiColors.RecordRedContainer
          item.isActive -> AkibukiColors.LightPrimary
          else -> AkibukiColors.LightSurface
        }
        val fg = when {
          item.isDestructive -> AkibukiColors.RecordRed
          item.isActive -> Color.White
          else -> AkibukiColors.LightInk
        }
        val borderColor = when {
          item.isDestructive -> AkibukiColors.RecordRed.copy(alpha = 0.28f)
          item.isActive -> AkibukiColors.LightPrimary
          isPinned -> AkibukiColors.LightPrimary.copy(alpha = 0.45f)
          else -> AkibukiColors.LightBorder
        }
        Surface(
          shape = AkibukiRadii.Button,
          color = bg,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier
            .weight(1f, fill = true)
            .clip(AkibukiRadii.Button)
            .combinedClickable(
              onClick = item.onClick,
              onLongClick = { onTogglePinTool(item.id) }
            )
            .testTag(item.tag)
        ) {
          Box(modifier = Modifier.fillMaxWidth()) {
            if (isPinned) {
              Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = "পিন করা",
                tint = if (item.isActive) Color.White else AkibukiColors.LightPrimary,
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(top = 5.dp, end = 5.dp)
                  .size(12.dp)
              )
            }
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = item.icon,
                contentDescription = item.label,
                tint = fg,
                modifier = Modifier.size(22.dp)
              )
              Text(
                text = item.label,
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = if (item.isActive || item.isDestructive) FontWeight.Bold else FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
              )
            }
          }
        }
      }
    }
  }
}
