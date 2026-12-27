package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.PencilGrade
import com.example.model.PencilPalette

private enum class DockSheetMode {
  NONE,
  BRUSH,
  ERASER,
  COLOR,
  SIZE_OPACITY
}

private val StudioSurface = Color(0xFFFFFFFF)
private val StudioAlabaster = Color(0xFFF8FAFC)
private val StudioHairline = Color(0xFFCBD5E1)
private val StudioCerulean = Color(0xFF0284C7)
private val StudioCeruleanSoft = Color(0xFFE0F2FE)
private val StudioViolet = Color(0xFF7C3AED)
private val StudioVioletSoft = Color(0xFFF5F3FF)
private val StudioOrange = Color(0xFFEA580C)
private val StudioOrangeSoft = Color(0xFFFFF7ED)
private val StudioCrimson = Color(0xFFDC2626)
private val StudioCrimsonSoft = Color(0xFFFEF2F2)
private val StudioInk = Color(0xFF0F172A)
private val StudioSlate = Color(0xFF475569)

/**
 * Light Modern fixed bottom studio dock:
 * - Zero horizontal scrolling!
 * - Slim fixed Quick Context Ribbon (Tracing, Grid, Symmetry, Undo, Pan, Size/Opacity).
 * - Fixed 6-slot primary bar (Brush, Eraser, Blender, Color, Layers, Record).
 * - Contextual animated slide-up pop-up sheets for pencil grades, eraser sizes, swatches & sliders.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun StudioToolDock(
  modifier: Modifier = Modifier,
  activePencil: PencilGrade,
  onSelectPencil: (PencilGrade) -> Unit,
  brushColor: Color,
  onSelectColor: (Color) -> Unit,
  brushSize: Float,
  onUpdateSize: (Float) -> Unit,
  brushOpacity: Float,
  onUpdateOpacity: (Float) -> Unit,
  isEraser: Boolean,
  onToggleEraser: (Boolean) -> Unit,
  isPanMode: Boolean,
  onTogglePanMode: (Boolean) -> Unit,
  onOpenColorWheel: () -> Unit,
  isRecording: Boolean,
  targetLayerName: String,
  onToggleRecord: () -> Unit,
  isLayerPanelOpen: Boolean = false,
  layersCount: Int = 1,
  onToggleLayers: () -> Unit = {},
  onUndo: () -> Unit = {},
  onUndoLongClick: () -> Unit = {},
  symmetryMode: com.example.model.SymmetryMode = com.example.model.SymmetryMode.OFF,
  onOpenSymmetry: () -> Unit = {},
  stabilizerStrength: com.example.model.StabilizerStrength = com.example.model.StabilizerStrength.SMOOTH,
  onOpenStabilizer: () -> Unit = {},
  isGridActive: Boolean = false,
  onOpenGrid: () -> Unit = {},
  paperTexture: com.example.model.PaperTextureType = com.example.model.PaperTextureType.COLD_PRESS,
  onOpenPaperTexture: () -> Unit = {},
  isTracingTextActive: Boolean = false,
  onOpenTracingText: () -> Unit = {},
  isEyedropperMode: Boolean = false,
  onToggleEyedropper: (Boolean) -> Unit = {},
  recentColors: List<Color> = emptyList()
) {
  var activeSheet by remember { mutableStateOf(DockSheetMode.NONE) }
  var brushGroupTab by remember { mutableIntStateOf(0) } // 0=Pencils, 1=Pens/Ink, 2=Specialty/Shade

  val defaultSwatches = remember {
    listOf(
      Color(0xFF1F242D),
      Color(0xFF0C0F15),
      Color(0xFF475569),
      Color(0xFF94A3B8),
      Color(0xFFDC2626),
      Color(0xFFEA580C),
      Color(0xFFF59E0B),
      Color(0xFF16A34A),
      Color(0xFF0284C7),
      Color(0xFF7C3AED),
      Color(0xFF92400E),
      Color(0xFFB45309)
    )
  }

  val isBrushSelected = !isEraser && !isPanMode && activePencil.code != "BLENDER"
  val isBlenderSelected = !isEraser && !isPanMode && activePencil.code == "BLENDER"

  Surface(
    modifier = modifier.fillMaxWidth(),
    color = StudioSurface,
    tonalElevation = 2.dp,
    shadowElevation = 8.dp
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
      // 1. Contextual Animated Slide-Up Sheet
      AnimatedVisibility(
        visible = activeSheet != DockSheetMode.NONE,
        enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeOut()
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(StudioAlabaster)
            .border(0.5.dp, StudioHairline)
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          when (activeSheet) {
            DockSheetMode.BRUSH -> {
              SheetHeader(
                title = "ব্রাশ ও পেন্সিল (${activePencil.code})",
                subtitle = activePencil.name,
                onClose = { activeSheet = DockSheetMode.NONE }
              )
              // Category Tabs: Pencils / Pens & Ink / Shading & Art
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                listOf("পেন্সিল", "কলম ও ইঙ্ক", "শেডিং ও আর্ট").forEachIndexed { idx, label ->
                  val sel = brushGroupTab == idx
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .background(if (sel) StudioCerulean else Color(0xFFE2E8F0))
                      .clickable { brushGroupTab = idx }
                      .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = label,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (sel) Color.White else StudioInk,
                      maxLines = 1
                    )
                  }
                }
              }

              val shownGrades = remember(brushGroupTab) {
                when (brushGroupTab) {
                  0 -> PencilPalette.ALL_QUICK_PENCILS.filter {
                    PencilPalette.isPencilTool(it.toolType) && it.code != "CHARCOAL_STICK" && it.code != "CONTE" && it.code != "SANGUINE"
                  }.ifEmpty { PencilPalette.ALL_QUICK_PENCILS.take(12) }
                  1 -> listOf(
                    PencilPalette.TECH_PEN,
                    PencilPalette.HAIR_PEN,
                    PencilPalette.DIP_PEN,
                    PencilPalette.BRUSH_PEN,
                    PencilPalette.HIGHLIGHT_PEN,
                    PencilPalette.MARKER,
                    PencilPalette.NEON_GLOW
                  )
                  else -> listOf(
                    PencilPalette.CHARCOAL,
                    PencilPalette.CHARCOAL_STICK,
                    PencilPalette.CONTE,
                    PencilPalette.SANGUINE,
                    PencilPalette.GRAPHITE_STICK,
                    PencilPalette.FLAT_SHADING,
                    PencilPalette.COLORED_PENCIL,
                    PencilPalette.HATCHING,
                    PencilPalette.BLENDER,
                    PencilPalette.WATERCOLOR,
                    PencilPalette.AIRBRUSH
                  )
                }
              }

              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                shownGrades.forEach { grade ->
                  val sel = !isEraser && activePencil.code == grade.code
                  Box(
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .background(if (sel) StudioCerulean else Color.White)
                      .border(
                        width = if (sel) 1.5.dp else 1.dp,
                        color = if (sel) StudioCerulean else StudioHairline,
                        shape = RoundedCornerShape(10.dp)
                      )
                      .clickable {
                        onTogglePanMode(false)
                        onToggleEraser(false)
                        onSelectPencil(grade)
                      }
                      .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      Box(
                        modifier = Modifier
                          .size(7.dp)
                          .clip(CircleShape)
                          .background(grade.graphiteColor)
                          .border(0.5.dp, Color.White, CircleShape)
                      )
                      Text(
                        text = grade.code,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (sel) Color.White else StudioInk
                      )
                    }
                  }
                }
              }

              CompactSizeOpacitySliders(
                brushSize = brushSize,
                onUpdateSize = onUpdateSize,
                brushOpacity = brushOpacity,
                onUpdateOpacity = onUpdateOpacity,
                accentColor = StudioCerulean
              )
            }

            DockSheetMode.ERASER -> {
              SheetHeader(
                title = "মুছনি (Eraser)",
                subtitle = "ব্যাসার্ধ ও নরম ভাব নিয়ন্ত্রণ করুন",
                onClose = { activeSheet = DockSheetMode.NONE }
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                listOf("সূক্ষ্ম 6" to 6f, "মাঝারি 14" to 14f, "বড় 26" to 26f, "ওয়াইড 44" to 44f).forEach { (label, sz) ->
                  val sel = brushSize == sz
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(10.dp))
                      .background(if (sel) StudioOrange else Color.White)
                      .border(1.dp, if (sel) StudioOrange else StudioHairline, RoundedCornerShape(10.dp))
                      .clickable {
                        onTogglePanMode(false)
                        onToggleEraser(true)
                        onUpdateSize(sz)
                      }
                      .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      label,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (sel) Color.White else StudioInk
                    )
                  }
                }
              }
              CompactSizeOpacitySliders(
                brushSize = brushSize,
                onUpdateSize = onUpdateSize,
                brushOpacity = brushOpacity,
                onUpdateOpacity = onUpdateOpacity,
                accentColor = StudioOrange
              )
            }

            DockSheetMode.COLOR -> {
              SheetHeader(
                title = "রঙ ও সোয়াচ",
                subtitle = "সাম্প্রতিক রঙ বা পুরো কালার হুইল বেছে নিন",
                onClose = { activeSheet = DockSheetMode.NONE }
              )
              val combined = (recentColors + defaultSwatches).distinct().take(12)
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                combined.forEach { swatch ->
                  val sel = !isEraser && brushColor == swatch
                  Box(
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .size(34.dp)
                      .clip(CircleShape)
                      .background(swatch)
                      .border(
                        width = if (sel) 2.5.dp else 1.dp,
                        color = if (sel) StudioCerulean else StudioHairline,
                        shape = CircleShape
                      )
                      .clickable {
                        onTogglePanMode(false)
                        onToggleEraser(false)
                        onSelectColor(swatch)
                      }
                  )
                }
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                SheetActionPill(
                  label = "কালার হুইল ও Hex",
                  icon = Icons.Default.Palette,
                  bg = StudioCerulean,
                  modifier = Modifier.weight(1f)
                ) {
                  activeSheet = DockSheetMode.NONE
                  onOpenColorWheel()
                }
                SheetActionPill(
                  label = if (isEyedropperMode) "পিকার চালু" else "রঙ পিকার",
                  icon = Icons.Default.Colorize,
                  bg = if (isEyedropperMode) StudioViolet else Color(0xFF334155),
                  modifier = Modifier.weight(1f)
                ) {
                  activeSheet = DockSheetMode.NONE
                  onToggleEyedropper(!isEyedropperMode)
                }
              }
            }

            DockSheetMode.SIZE_OPACITY -> {
              SheetHeader(
                title = "সাইজ, অপাসিটি ও স্মুথনেস",
                subtitle = "স্ট্যাবিলাইজার: ${stabilizerStrength.levelPercent}% • পেপার: ${paperTexture.title.take(12)}",
                onClose = { activeSheet = DockSheetMode.NONE }
              )
              CompactSizeOpacitySliders(
                brushSize = brushSize,
                onUpdateSize = onUpdateSize,
                brushOpacity = brushOpacity,
                onUpdateOpacity = onUpdateOpacity,
                accentColor = StudioCerulean
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                QuickHelperChip(
                  label = "স্মুথ ${stabilizerStrength.levelPercent}%",
                  active = stabilizerStrength != com.example.model.StabilizerStrength.OFF,
                  activeColor = Color(0xFF16A34A),
                  modifier = Modifier.weight(1f),
                  onClick = onOpenStabilizer
                )
                QuickHelperChip(
                  label = "পেপার",
                  active = false,
                  activeColor = Color(0xFFD97706),
                  modifier = Modifier.weight(1f),
                  onClick = onOpenPaperTexture
                )
                QuickHelperChip(
                  label = if (isPanMode) "মুভ অন" else "মুভ",
                  active = isPanMode,
                  activeColor = StudioSlate,
                  modifier = Modifier.weight(1f),
                  onClick = { onTogglePanMode(!isPanMode) }
                )
              }
            }

            DockSheetMode.NONE -> Unit
          }
        }
      }

      HorizontalDivider(color = StudioHairline, thickness = 0.7.dp)

      // 2. Slim Fixed Quick Context Ribbon (Zero Scrolling: Tracing, Grid, Symmetry, Undo, Pan, Size/Opacity)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(StudioAlabaster)
          .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        RibbonIconChip(
          label = "ট্রেসিং",
          icon = Icons.Default.TextFields,
          active = isTracingTextActive,
          activeBg = StudioVioletSoft,
          activeTint = StudioViolet,
          modifier = Modifier.weight(1f),
          onClick = onOpenTracingText
        )
        RibbonIconChip(
          label = "গ্রিড",
          icon = Icons.Default.GridOn,
          active = isGridActive,
          activeBg = StudioCeruleanSoft,
          activeTint = StudioCerulean,
          modifier = Modifier.weight(1f),
          onClick = onOpenGrid
        )
        RibbonIconChip(
          label = "সিমেট্রি",
          icon = Icons.Default.AutoAwesome,
          active = symmetryMode != com.example.model.SymmetryMode.OFF,
          activeBg = StudioVioletSoft,
          activeTint = StudioViolet,
          modifier = Modifier.weight(1f),
          onClick = onOpenSymmetry
        )
        Box(
          modifier = Modifier
            .weight(0.9f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .border(0.8.dp, StudioHairline, RoundedCornerShape(10.dp))
            .combinedClickable(
              onClick = onUndo,
              onLongClick = onUndoLongClick
            )
            .padding(horizontal = 4.dp, vertical = 5.dp),
          contentAlignment = Alignment.Center
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Icon(
              Icons.AutoMirrored.Filled.Undo,
              contentDescription = "আনডু",
              tint = StudioInk,
              modifier = Modifier.size(14.dp)
            )
            Text("আনডু", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = StudioInk, maxLines = 1)
          }
        }
        RibbonIconChip(
          label = "${brushSize.toInt()}px",
          icon = Icons.Default.Tune,
          active = activeSheet == DockSheetMode.SIZE_OPACITY,
          activeBg = StudioCeruleanSoft,
          activeTint = StudioCerulean,
          modifier = Modifier.weight(0.95f),
          onClick = {
            activeSheet = if (activeSheet == DockSheetMode.SIZE_OPACITY) DockSheetMode.NONE else DockSheetMode.SIZE_OPACITY
          }
        )
      }

      HorizontalDivider(color = StudioHairline, thickness = 0.6.dp)

      // 3. Fixed 6-Slot Primary Studio Dock (Never Scrolls!)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(StudioSurface)
          .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
      ) {
        DockSlotButton(
          label = activePencil.code.take(5),
          icon = Icons.Default.Brush,
          selected = isBrushSelected,
          accent = StudioCerulean,
          softBg = StudioCeruleanSoft,
          modifier = Modifier.weight(1f),
          onClick = {
            if (isBrushSelected) {
              activeSheet = if (activeSheet == DockSheetMode.BRUSH) DockSheetMode.NONE else DockSheetMode.BRUSH
            } else {
              onTogglePanMode(false)
              onToggleEraser(false)
              if (activePencil.code == "BLENDER") {
                onSelectPencil(PencilPalette.getGrade("2B"))
              }
              activeSheet = DockSheetMode.BRUSH
            }
          }
        )

        DockSlotButton(
          label = "মুছনি",
          icon = Icons.Default.CleaningServices,
          selected = isEraser && !isPanMode,
          accent = StudioOrange,
          softBg = StudioOrangeSoft,
          modifier = Modifier.weight(1f),
          onClick = {
            if (isEraser) {
              activeSheet = if (activeSheet == DockSheetMode.ERASER) DockSheetMode.NONE else DockSheetMode.ERASER
            } else {
              onTogglePanMode(false)
              onToggleEraser(true)
              activeSheet = DockSheetMode.ERASER
            }
          }
        )

        DockSlotButton(
          label = "ব্লেন্ড",
          icon = Icons.Default.BlurOn,
          selected = isBlenderSelected,
          accent = StudioSlate,
          softBg = Color(0xFFF1F5F9),
          modifier = Modifier.weight(1f),
          onClick = {
            onTogglePanMode(false)
            onToggleEraser(false)
            onSelectPencil(PencilPalette.BLENDER)
            activeSheet = if (isBlenderSelected && activeSheet == DockSheetMode.SIZE_OPACITY) DockSheetMode.NONE else DockSheetMode.SIZE_OPACITY
          }
        )

        // Color Slot with live ring
        Column(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (activeSheet == DockSheetMode.COLOR) StudioCeruleanSoft else Color.Transparent)
            .clickable {
              activeSheet = if (activeSheet == DockSheetMode.COLOR) DockSheetMode.NONE else DockSheetMode.COLOR
            }
            .padding(vertical = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .clip(CircleShape)
              .background(
                Brush.sweepGradient(
                  listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                )
              ),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .size(13.dp)
                .clip(CircleShape)
                .background(if (isEraser) Color.White else brushColor)
                .border(1.5.dp, Color.White, CircleShape)
            )
          }
          Text(
            text = "রঙ",
            fontSize = 9.5.sp,
            fontWeight = if (activeSheet == DockSheetMode.COLOR) FontWeight.Bold else FontWeight.SemiBold,
            color = if (activeSheet == DockSheetMode.COLOR) StudioCerulean else StudioSlate,
            maxLines = 1
          )
        }

        DockSlotButton(
          label = "লেয়ার $layersCount",
          icon = Icons.Default.Layers,
          selected = isLayerPanelOpen,
          accent = StudioCerulean,
          softBg = StudioCeruleanSoft,
          modifier = Modifier.weight(1f),
          onClick = {
            activeSheet = DockSheetMode.NONE
            onToggleLayers()
          }
        )

        DockSlotButton(
          label = if (isRecording) "চলছে" else "রেকর্ড",
          icon = Icons.Default.FiberManualRecord,
          selected = isRecording,
          accent = StudioCrimson,
          softBg = StudioCrimsonSoft,
          forceTint = StudioCrimson,
          modifier = Modifier.weight(1f),
          onClick = {
            activeSheet = DockSheetMode.NONE
            onToggleRecord()
          }
        )
      }
    }
  }
}

@Composable
private fun DockSlotButton(
  label: String,
  icon: ImageVector,
  selected: Boolean,
  accent: Color,
  softBg: Color,
  forceTint: Color? = null,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val tint = when {
    selected -> accent
    forceTint != null -> forceTint
    else -> StudioSlate
  }
  Column(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(12.dp))
      .background(if (selected) softBg else Color.Transparent)
      .clickable(onClick = onClick)
      .padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(2.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = label,
      tint = tint,
      modifier = Modifier.size(21.dp)
    )
    Text(
      text = label,
      fontSize = 9.5.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
      color = if (selected) accent else (forceTint ?: StudioSlate),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun RibbonIconChip(
  label: String,
  icon: ImageVector,
  active: Boolean,
  activeBg: Color,
  activeTint: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Row(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .background(if (active) activeBg else Color.White)
      .border(0.8.dp, if (active) activeTint.copy(alpha = 0.5f) else StudioHairline, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 4.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center
  ) {
    Icon(
      icon,
      contentDescription = label,
      tint = if (active) activeTint else StudioSlate,
      modifier = Modifier.size(13.dp)
    )
    Spacer(modifier = Modifier.width(3.dp))
    Text(
      text = label,
      fontSize = 9.2.sp,
      fontWeight = FontWeight.Bold,
      color = if (active) activeTint else StudioInk,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
private fun SheetHeader(
  title: String,
  subtitle: String,
  onClose: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = StudioInk)
      Text(subtitle, fontSize = 9.5.sp, color = StudioSlate, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    Box(
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .clip(CircleShape)
        .background(Color(0xFFE2E8F0))
        .clickable(onClick = onClose)
        .padding(6.dp),
      contentAlignment = Alignment.Center
    ) {
      Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = StudioInk, modifier = Modifier.size(15.dp))
    }
  }
}

@Composable
private fun CompactSizeOpacitySliders(
  brushSize: Float,
  onUpdateSize: (Float) -> Unit,
  brushOpacity: Float,
  onUpdateOpacity: (Float) -> Unit,
  accentColor: Color
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .background(Color.White)
      .border(0.8.dp, StudioHairline, RoundedCornerShape(10.dp))
      .padding(horizontal = 10.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("সাইজ", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = StudioSlate)
        Text("${brushSize.toInt()}px", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = accentColor)
      }
      Slider(
        value = brushSize,
        onValueChange = onUpdateSize,
        valueRange = 1f..60f,
        colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
        modifier = Modifier.fillMaxWidth().height(26.dp)
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("অপাসিটি", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = StudioSlate)
        Text("${(brushOpacity * 100).toInt()}%", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = accentColor)
      }
      Slider(
        value = brushOpacity,
        onValueChange = onUpdateOpacity,
        valueRange = 0.05f..1.0f,
        colors = SliderDefaults.colors(thumbColor = accentColor, activeTrackColor = accentColor),
        modifier = Modifier.fillMaxWidth().height(26.dp)
      )
    }
  }
}

@Composable
private fun SheetActionPill(
  label: String,
  icon: ImageVector,
  bg: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Row(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Center
  ) {
    Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
    Spacer(modifier = Modifier.width(5.dp))
    Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
  }
}

@Composable
private fun QuickHelperChip(
  label: String,
  active: Boolean,
  activeColor: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(10.dp))
      .background(if (active) activeColor.copy(alpha = 0.14f) else Color.White)
      .border(1.dp, if (active) activeColor else StudioHairline, RoundedCornerShape(10.dp))
      .clickable(onClick = onClick)
      .padding(vertical = 8.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      fontSize = 10.sp,
      fontWeight = FontWeight.Bold,
      color = if (active) activeColor else StudioInk,
      maxLines = 1
    )
  }
}
