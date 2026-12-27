package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Gradient
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import com.example.model.ActiveCanvasTool
import com.example.model.CustomBrushPreset
import com.example.model.PaperTextureType
import com.example.model.PencilGrade
import com.example.model.PencilPalette
import com.example.model.PencilStroke
import com.example.model.StrokePoint
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun BrushLibraryDialog(
  activePencil: PencilGrade,
  brushSize: Float,
  brushOpacity: Float,
  brushColor: Color,
  isEraser: Boolean,
  paperTexture: PaperTextureType = PaperTextureType.COLD_PRESS,
  onSelectPencil: (PencilGrade) -> Unit,
  onUpdateSize: (Float) -> Unit,
  onUpdateOpacity: (Float) -> Unit,
  onUpdatePencilPhysics: (PencilGrade) -> Unit = {},
  onColorWheelClick: () -> Unit,
  onDismiss: () -> Unit,
  // Phase 1: Favorites, Recent 8, Custom Brushes & Fill Tools quick access
  favoriteCodes: List<String> = emptyList(),
  recentCodes: List<String> = emptyList(),
  customBrushes: List<CustomBrushPreset> = emptyList(),
  activeCanvasTool: ActiveCanvasTool = ActiveCanvasTool.BRUSH,
  onToggleFavorite: (String) -> Unit = {},
  onSelectFillTool: (ActiveCanvasTool) -> Unit = {},
  onCreateCustomBrush: () -> Unit = {},
  onEditCustomBrush: (CustomBrushPreset) -> Unit = {},
  onDuplicateCustomBrush: (CustomBrushPreset) -> Unit = {},
  onDeleteCustomBrush: (CustomBrushPreset) -> Unit = {},
  onExportCustomBrushes: () -> Unit = {},
  onImportCustomBrushes: () -> Unit = {}
) {
  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Library, 1 = Settings

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Column(
      modifier = Modifier
        .width(360.dp)
        .fillMaxHeight(0.86f)
        .clip(AkibukiRadii.Card)
        .background(AkibukiColors.LightBackground)
        .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Card)
    ) {
      // 1. Top Akibuki Light Tabs (Library / Tuning)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(AkibukiColors.LightSurfaceSoft)
          .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (selectedTab == 0) AkibukiColors.LightPrimary else Color.Transparent)
            .clickable { selectedTab = 0 },
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
              Icons.Default.GridView,
              contentDescription = "ব্রাশ তালিকা",
              tint = if (selectedTab == 0) Color.White else AkibukiColors.LightInk,
              modifier = Modifier.size(18.dp)
            )
            Text(
              "ব্রাশ তালিকা",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium,
              color = if (selectedTab == 0) Color.White else AkibukiColors.LightInk
            )
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(AkibukiRadii.Chip)
            .background(if (selectedTab == 1) AkibukiColors.LightPrimary else Color.Transparent)
            .clickable { selectedTab = 1 },
          contentAlignment = Alignment.Center
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(
              Icons.Default.Tune,
              contentDescription = "ব্রাশ সেটিংস",
              tint = if (selectedTab == 1) Color.White else AkibukiColors.LightInk,
              modifier = Modifier.size(18.dp)
            )
            Text(
              "সেটিংস",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium,
              color = if (selectedTab == 1) Color.White else AkibukiColors.LightInk
            )
          }
        }
      }

      // 2. Stroke Curve Preview
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(60.dp)
          .background(AkibukiColors.LightSurface)
          .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(44.dp)) {
          val w = size.width
          val h = size.height
          if (isEraser) {
            val path = Path()
            path.moveTo(20f, h * 0.7f)
            path.cubicTo(w * 0.35f, h * 0.1f, w * 0.65f, h * 0.9f, w - 20f, h * 0.3f)
            drawPath(
              path = path,
              color = AkibukiColors.LightSecondary,
              alpha = brushOpacity,
              style = Stroke(
                width = brushSize.coerceIn(1f, 30f),
                cap = StrokeCap.Round
              )
            )
          } else {
            val p0 = Offset(18f, h * 0.72f)
            val p1 = Offset(w * 0.35f, h * 0.08f)
            val p2 = Offset(w * 0.65f, h * 0.92f)
            val p3 = Offset(w - 18f, h * 0.28f)
            val steps = 28
            val pts = List(steps + 1) { i ->
              val t = i.toFloat() / steps.toFloat()
              val mt = 1f - t
              val x = mt * mt * mt * p0.x + 3f * mt * mt * t * p1.x + 3f * mt * t * t * p2.x + t * t * t * p3.x
              val y = mt * mt * mt * p0.y + 3f * mt * mt * t * p1.y + 3f * mt * t * t * p2.y + t * t * t * p3.y
              val pressure = (0.18f + 0.80f * sin(t * PI).toFloat()).coerceIn(0.12f, 0.98f)
              StrokePoint(offset = Offset(x, y), pressure = pressure, timestampMs = i * 16L)
            }
            val previewStroke = PencilStroke(
              id = "preview_stroke",
              points = pts,
              color = brushColor,
              width = brushSize.coerceIn(1.2f, 28f),
              opacity = brushOpacity.coerceIn(0.08f, 1f),
              pencilGrade = activePencil.code,
              isEraser = false,
              taperStartOverride = activePencil.taperStart,
              taperEndOverride = activePencil.taperEnd,
              toothOverride = activePencil.toothSensitivity,
              buildupOverride = activePencil.buildupRate
            )
            drawIntoCanvas { c ->
              RealisticPencilEngine.drawStroke(
                canvas = c.nativeCanvas,
                stroke = previewStroke,
                scale = 1f,
                layerAlpha = 1f,
                paperTexture = paperTexture
              )
            }
          }
        }
      }

      // 3. Current Brush Title
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = if (isEraser) "মুছনি" else activePencil.name,
            fontFamily = HindSiliguri,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Text(
            text = if (isEraser) "পরিষ্কার করার টুল" else "${activePencil.hardness} • কাগজের সাথে মানানসই",
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.LightSecondary
          )
        }
        if (!isEraser) {
          val isCurFav = activePencil.code in favoriteCodes
          IconButton(
            onClick = { onToggleFavorite(activePencil.code) },
            modifier = Modifier.testTag("brush_header_star_btn")
          ) {
            Icon(
              imageVector = if (isCurFav) Icons.Default.Star else Icons.Default.StarOutline,
              contentDescription = if (isCurFav) "প্রিয় থেকে সরান" else "প্রিয় ব্রাশে যোগ করুন",
              tint = if (isCurFav) AkibukiColors.LightAmber else AkibukiColors.LightSecondary
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(AkibukiColors.LightBorder)
      )

      // 4. Tab Content: Library or Settings
      if (selectedTab == 0) {
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          // --- FILL TOOLS QUICK ROW ("রঙ ভরাট") ---
          item {
            Text(
              text = "রঙ ভরাট",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary,
              modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              val fillChoices = listOf(
                Triple(ActiveCanvasTool.FLOOD_FILL, "বালতি ভরাট", Icons.Default.FormatColorFill),
                Triple(ActiveCanvasTool.LASSO_FILL, "ল্যাসো ভরাট", Icons.Default.Gesture),
                Triple(ActiveCanvasTool.GRADIENT_FILL, "গ্রেডিয়েন্ট", Icons.Default.Gradient)
              )
              fillChoices.forEach { (tool, label, icon) ->
                val selected = activeCanvasTool == tool
                Surface(
                  onClick = {
                    onSelectFillTool(tool)
                    onDismiss()
                  },
                  shape = AkibukiRadii.Chip,
                  color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
                  border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                  modifier = Modifier.weight(1f).height(56.dp).testTag("lib_fill_${tool.name.lowercase()}")
                ) {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(horizontal = 4.dp)
                  ) {
                    Icon(
                      imageVector = icon,
                      contentDescription = label,
                      tint = if (selected) Color.White else AkibukiColors.LightPrimary,
                      modifier = Modifier.size(19.dp)
                    )
                    Text(
                      text = label,
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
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

          // --- FAVORITE BRUSHES ROW ("প্রিয় ব্রাশ") ---
          if (favoriteCodes.isNotEmpty()) {
            item {
              Text(
                text = "প্রিয় ব্রাশ",
                fontFamily = HindSiliguri,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightAmber,
                modifier = Modifier.padding(bottom = 8.dp)
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(favoriteCodes, key = { "fav_$it" }) { code ->
                  val g = CustomBrushManager.resolveGrade(code, customBrushes)
                  QuickBrushChip(
                    label = g.name.substringBefore(" (").take(14),
                    isSelected = !isEraser && activePencil.code == g.code,
                    isFavorite = true,
                    onClick = { onSelectPencil(g) },
                    onToggleFavorite = { onToggleFavorite(code) }
                  )
                }
              }
            }
          }

          // --- RECENT BRUSHES ROW ("সাম্প্রতিক") ---
          if (recentCodes.isNotEmpty()) {
            item {
              Text(
                text = "সাম্প্রতিক",
                fontFamily = HindSiliguri,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightSecondary,
                modifier = Modifier.padding(bottom = 8.dp)
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recentCodes.take(CustomBrushManager.MAX_RECENT_BRUSHES), key = { "rec_$it" }) { code ->
                  val g = CustomBrushManager.resolveGrade(code, customBrushes)
                  QuickBrushChip(
                    label = g.name.substringBefore(" (").take(14),
                    isSelected = !isEraser && activePencil.code == g.code,
                    isFavorite = code in favoriteCodes,
                    onClick = { onSelectPencil(g) },
                    onToggleFavorite = { onToggleFavorite(code) }
                  )
                }
              }
            }
          }

          // --- CUSTOM BRUSHES ("আমার ব্রাশ") ---
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "আমার ব্রাশ",
                fontFamily = HindSiliguri,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightPrimary
              )
              Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                IconButton(onClick = onImportCustomBrushes, modifier = Modifier.testTag("custom_brush_import_btn")) {
                  Icon(Icons.Default.FileUpload, contentDescription = "ব্রাশ ইম্পোর্ট", tint = AkibukiColors.LightInk, modifier = Modifier.size(19.dp))
                }
                IconButton(
                  onClick = onExportCustomBrushes,
                  enabled = customBrushes.isNotEmpty(),
                  modifier = Modifier.testTag("custom_brush_export_btn")
                ) {
                  Icon(
                    Icons.Default.FileDownload,
                    contentDescription = "ব্রাশ এক্সপোর্ট",
                    tint = if (customBrushes.isNotEmpty()) AkibukiColors.LightPrimary else AkibukiColors.LightSecondary,
                    modifier = Modifier.size(19.dp)
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = onCreateCustomBrush,
                shape = AkibukiRadii.Button,
                border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("create_custom_brush_btn")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                  text = "নিজের ব্রাশ বানান",
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = AkibukiColors.LightPrimary
                )
              }

              if (customBrushes.isEmpty()) {
                Text(
                  text = "যেকোনো ব্রাশ কপি করে নিজের মতো নাম, নিব অ্যাঙ্গেল ও চাপ কার্ভ সেট করুন।",
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = AkibukiColors.LightSecondary
                )
              } else {
                customBrushes.forEach { preset ->
                  val isSel = !isEraser && activePencil.code == preset.id
                  val isFav = preset.id in favoriteCodes
                  Surface(
                    onClick = { onSelectPencil(preset.toPencilGrade()) },
                    shape = AkibukiRadii.Chip,
                    color = if (isSel) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
                    border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Row(
                      modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp),
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Icon(
                        imageVector = Icons.Default.Brush,
                        contentDescription = null,
                        tint = if (isSel) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
                        modifier = Modifier.size(18.dp)
                      )
                      Spacer(Modifier.width(8.dp))
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = preset.name,
                          fontFamily = HindSiliguri,
                          fontSize = 13.sp,
                          fontWeight = FontWeight.Bold,
                          color = AkibukiColors.LightInk,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                        Text(
                          text = if (preset.params.usesCalligraphyNib) "ক্যালিগ্রাফি নিব ${toBanglaDigits(preset.params.nibAngleDeg.toInt())}°" else "কাস্টম ব্রাশ",
                          fontFamily = HindSiliguri,
                          fontSize = 11.sp,
                          color = AkibukiColors.LightSecondary
                        )
                      }
                      IconButton(onClick = { onToggleFavorite(preset.id) }) {
                        Icon(
                          imageVector = if (isFav) Icons.Default.Star else Icons.Default.StarOutline,
                          contentDescription = "প্রিয় করুন",
                          tint = if (isFav) AkibukiColors.LightAmber else AkibukiColors.LightSecondary,
                          modifier = Modifier.size(18.dp)
                        )
                      }
                      IconButton(onClick = { onEditCustomBrush(preset) }) {
                        Icon(Icons.Default.Edit, contentDescription = "সম্পাদনা", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
                      }
                      IconButton(onClick = { onDuplicateCustomBrush(preset) }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "কপি", tint = AkibukiColors.LightInk, modifier = Modifier.size(17.dp))
                      }
                      IconButton(onClick = { onDeleteCustomBrush(preset) }) {
                        Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = AkibukiColors.RecordRed, modifier = Modifier.size(17.dp))
                      }
                    }
                  }
                }
              }
            }
          }

          // --- PORTRAIT & SKETCHING SECTION (Inspired by Image 1: Pen, Brush Pen, Charcoal, Blender) ---
          item {
            Text(
              text = "পোর্ট্রেট ও স্কেচ টুলস",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary,
              modifier = Modifier.padding(bottom = 8.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "টেকনিক্যাল পেন",
                  badge = "০.৩ মিমি",
                  iconText = "🖋️",
                  isSelected = !isEraser && activePencil.code == "TECH_PEN",
                  badgeColor = AkibukiColors.LightPrimary,
                  onClick = { onSelectPencil(PencilPalette.TECH_PEN) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "ব্রাশ কলম",
                  badge = "ব্রাশ",
                  iconText = "🖌️",
                  isSelected = !isEraser && activePencil.code == "BRUSH_PEN",
                  badgeColor = AkibukiColors.LightPrimary,
                  onClick = { onSelectPencil(PencilPalette.BRUSH_PEN) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "চারকোল পেন্সিল",
                  badge = "কার্বন",
                  iconText = "🖤",
                  isSelected = !isEraser && activePencil.code == "CHARCOAL",
                  badgeColor = AkibukiColors.LightInk,
                  onClick = { onSelectPencil(PencilPalette.CHARCOAL) }
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "ব্লেন্ডিং স্টাম্প",
                  badge = "ব্লেন্ড",
                  iconText = "🌫️",
                  isSelected = !isEraser && activePencil.code == "BLENDER",
                  badgeColor = AkibukiColors.LightSecondary,
                  onClick = { onSelectPencil(PencilPalette.BLENDER) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "হাইলাইট মুছনি",
                  badge = "হাইলাইট",
                  iconText = "✨",
                  isSelected = isEraser && activePencil.code == "KNEADED",
                  badgeColor = AkibukiColors.LightAmber,
                  onClick = { onSelectPencil(PencilPalette.KNEADED_ERASER) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "২বি পেন্সিল",
                  badge = "২বি",
                  iconText = "✏️",
                  isSelected = !isEraser && activePencil.code == "2B",
                  badgeColor = AkibukiColors.LightInk,
                  onClick = { onSelectPencil(PencilPalette.getGrade("2B")) }
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "হেয়ার পেন",
                  badge = "০.১৫ মিমি",
                  iconText = "🪮",
                  isSelected = !isEraser && activePencil.code == "HAIR_PEN",
                  badgeColor = AkibukiColors.LightInk,
                  onClick = { onSelectPencil(PencilPalette.HAIR_PEN) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "হোয়াইট জেল",
                  badge = "উজ্জ্বল",
                  iconText = "🌟",
                  isSelected = !isEraser && activePencil.code == "HIGHLIGHT_PEN",
                  badgeColor = AkibukiColors.LightAmber,
                  onClick = { onSelectPencil(PencilPalette.HIGHLIGHT_PEN) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "জলরঙ ব্রাশ",
                  badge = "ওয়াশ",
                  iconText = "🎨",
                  isSelected = !isEraser && activePencil.code == "WATERCOLOR",
                  badgeColor = AkibukiColors.LightPrimary,
                  onClick = { onSelectPencil(PencilPalette.WATERCOLOR) }
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "এয়ারব্রাশ",
                  badge = "নরম",
                  iconText = "💨",
                  isSelected = !isEraser && activePencil.code == "AIRBRUSH",
                  badgeColor = AkibukiColors.LightSecondary,
                  onClick = { onSelectPencil(PencilPalette.AIRBRUSH) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "জি-পেন",
                  badge = "ডিপ কলম",
                  iconText = "✒️",
                  isSelected = !isEraser && activePencil.code == "DIP_PEN",
                  badgeColor = AkibukiColors.LightInk,
                  onClick = { onSelectPencil(PencilPalette.DIP_PEN) }
                )

                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "হ্যাচিং পেন্সিল",
                  badge = "ক্রস শেড",
                  iconText = "📐",
                  isSelected = !isEraser && activePencil.code == "HATCHING",
                  badgeColor = AkibukiColors.LightSecondary,
                  onClick = { onSelectPencil(PencilPalette.HATCHING) }
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "নিয়ন পেন",
                  badge = "গ্লো",
                  iconText = "⚡",
                  isSelected = !isEraser && activePencil.code == "NEON_GLOW",
                  badgeColor = AkibukiColors.LightAmber,
                  onClick = { onSelectPencil(PencilPalette.NEON_GLOW) }
                )
                Spacer(modifier = Modifier.weight(1f))
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }

          // --- STUDIO REAL BRUSHES SECTION (Oil/Acrylic, Fan, Palette Knife, Pastels, Gold Ink) ---
          item {
            Text(
              text = "বাস্তব ব্রাশ ও কালি",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightAmber,
              modifier = Modifier.padding(bottom = 8.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "ফ্ল্যাট ও ফিলবার্ট",
                  badge = "অয়েল",
                  iconText = "🖌️",
                  isSelected = !isEraser && activePencil.code == "FLAT_BRISTLE",
                  badgeColor = AkibukiColors.LightPrimary,
                  onClick = { onSelectPencil(PencilPalette.FLAT_BRISTLE) }
                )
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "ড্রাই ও ফ্যান",
                  badge = "ফ্যান",
                  iconText = "🌿",
                  isSelected = !isEraser && activePencil.code == "DRY_FAN_BRUSH",
                  badgeColor = AkibukiColors.LightPrimary,
                  onClick = { onSelectPencil(PencilPalette.DRY_FAN_BRUSH) }
                )
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "প্যালেট নাইফ",
                  badge = "ঘন",
                  iconText = "🔪",
                  isSelected = !isEraser && activePencil.code == "PALETTE_KNIFE",
                  badgeColor = AkibukiColors.LightAmber,
                  onClick = { onSelectPencil(PencilPalette.PALETTE_KNIFE) }
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "অয়েল প্যাস্টেল",
                  badge = "প্যাস্টেল",
                  iconText = "🖍️",
                  isSelected = !isEraser && activePencil.code == "OIL_PASTEL",
                  badgeColor = AkibukiColors.LightInk,
                  onClick = { onSelectPencil(PencilPalette.OIL_PASTEL) }
                )
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "সফট চক",
                  badge = "চক",
                  iconText = "☁️",
                  isSelected = !isEraser && activePencil.code == "SOFT_CHALK",
                  badgeColor = AkibukiColors.LightAmber,
                  onClick = { onSelectPencil(PencilPalette.SOFT_CHALK) }
                )
                BrushItemCard(
                  modifier = Modifier.weight(1f),
                  name = "সোনালি কালি",
                  badge = "গোল্ড",
                  iconText = "✨",
                  isSelected = !isEraser && activePencil.code == "METALLIC_GOLD",
                  badgeColor = AkibukiColors.LightAmber,
                  onClick = { onSelectPencil(PencilPalette.METALLIC_GOLD_PEN) }
                )
              }
            }
          }

          item {
            Text(
              text = "মুছনি ও কলম",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk,
              modifier = Modifier.padding(bottom = 8.dp)
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              BrushItemCard(
                modifier = Modifier.weight(1f),
                name = "মুছনি",
                badge = "মুছনি",
                iconText = "🧽",
                isSelected = isEraser,
                badgeColor = AkibukiColors.RecordRed,
                onClick = { onSelectPencil(PencilPalette.ERASER) }
              )
              BrushItemCard(
                modifier = Modifier.weight(1f),
                name = "ইঙ্কিং পেন",
                badge = "কলম",
                iconText = "✒️",
                isSelected = !isEraser && activePencil.code == "PEN",
                badgeColor = AkibukiColors.LightInk,
                onClick = { onSelectPencil(PencilPalette.PEN) }
              )
              BrushItemCard(
                modifier = Modifier.weight(1f),
                name = "মার্কার",
                badge = "মার্কার",
                iconText = "🖊️",
                isSelected = !isEraser && activePencil.code == "MARKER",
                badgeColor = AkibukiColors.LightSecondary,
                onClick = { onSelectPencil(PencilPalette.MARKER) }
              )
            }
          }

          item {
            Text(
              text = "পেন্সিল (১৫টি)",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk,
              modifier = Modifier.padding(bottom = 8.dp)
            )
            val rows = PencilPalette.PENCILS.chunked(5)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              rows.forEach { rowPencils ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  rowPencils.forEach { pencil ->
                    val isSelected = !isEraser && activePencil.code == pencil.code
                    PencilIconView(
                      pencil = pencil,
                      isSelected = isSelected,
                      onClick = { onSelectPencil(pencil) }
                    )
                  }
                }
              }
            }
          }

          item {
            Text(
              text = "মেকানিক্যাল ও ফাইন",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary,
              modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.MECH_03,
                label = "মেক ০.৩",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "M0.3",
                badgeColor = AkibukiColors.LightPrimary,
                onClick = { onSelectPencil(PencilPalette.MECH_03) }
              )
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.MECH_05,
                label = "মেক ০.৫",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "M0.5",
                badgeColor = AkibukiColors.LightPrimary,
                onClick = { onSelectPencil(PencilPalette.MECH_05) }
              )
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.HATCHING,
                label = "হ্যাচিং",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "HATCHING",
                badgeColor = AkibukiColors.LightInk,
                onClick = { onSelectPencil(PencilPalette.HATCHING) }
              )
            }
          }

          item {
            Text(
              text = "শেডিং ও স্টিক",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk,
              modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.GRAPHITE_STICK,
                label = "গ্রাফাইট",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "GSTK",
                badgeColor = AkibukiColors.LightInk,
                onClick = { onSelectPencil(PencilPalette.GRAPHITE_STICK) }
              )
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.FLAT_SHADING,
                label = "ফ্ল্যাট শেড",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "FLAT",
                badgeColor = AkibukiColors.LightInk,
                onClick = { onSelectPencil(PencilPalette.FLAT_SHADING) }
              )
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.CHARCOAL_STICK,
                label = "চারকোল",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "CSTK",
                badgeColor = AkibukiColors.LightInk,
                onClick = { onSelectPencil(PencilPalette.CHARCOAL_STICK) }
              )
            }
          }

          item {
            Text(
              text = "কালার্ড ও ক্লাসিক",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightAmber,
              modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.COLORED_PENCIL,
                label = "কালার্ড",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "COLP",
                badgeColor = AkibukiColors.LightPrimary,
                onClick = { onSelectPencil(PencilPalette.COLORED_PENCIL) }
              )
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.SANGUINE,
                label = "স্যাঙ্গুইন",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "SANG",
                badgeColor = AkibukiColors.LightAmber,
                onClick = { onSelectPencil(PencilPalette.SANGUINE) }
              )
              SpecialtyPencilCard(
                modifier = Modifier.weight(1f),
                pencil = PencilPalette.CONTE,
                label = "কন্টে",
                paperTexture = paperTexture,
                isSelected = !isEraser && activePencil.code == "CONT",
                badgeColor = AkibukiColors.LightInk,
                onClick = { onSelectPencil(PencilPalette.CONTE) }
              )
            }
          }
        }
      } else {
        // --- SETTINGS TAB (Size, Opacity & Live Pencil Physics Sliders) ---
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("আকার", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
              Text("${toBanglaDigits(brushSize.toInt())} পিক্সেল", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
            }
            Slider(
              value = brushSize,
              onValueChange = onUpdateSize,
              valueRange = 1f..80f,
              colors = SliderDefaults.colors(
                thumbColor = AkibukiColors.LightPrimary,
                activeTrackColor = AkibukiColors.LightPrimary,
                inactiveTrackColor = AkibukiColors.LightBorder
              )
            )
          }

          Column {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text("গাঢ়ত্ব", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
              Text("${toBanglaDigits((brushOpacity * 100).toInt())}%", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
            }
            Slider(
              value = brushOpacity,
              onValueChange = onUpdateOpacity,
              valueRange = 0.05f..1.0f,
              colors = SliderDefaults.colors(
                thumbColor = AkibukiColors.LightPrimary,
                activeTrackColor = AkibukiColors.LightPrimary,
                inactiveTrackColor = AkibukiColors.LightBorder
              )
            )
          }
          if (!isEraser) {
            val defaultGrade = PencilPalette.getGrade(activePencil.code)
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(AkibukiRadii.Chip)
                .background(AkibukiColors.LightSurface)
                .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
                .padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = "পেন্সিলের বৈশিষ্ট্য",
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Bold,
                  color = AkibukiColors.LightInk
                )
                Box(
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(AkibukiRadii.Chip)
                    .background(AkibukiColors.LightPrimaryContainer)
                    .border(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.4f), AkibukiRadii.Chip)
                    .clickable {
                      onUpdatePencilPhysics(
                        activePencil.copy(
                          taperStart = defaultGrade.taperStart,
                          taperEnd = defaultGrade.taperEnd,
                          toothSensitivity = defaultGrade.toothSensitivity,
                          buildupRate = defaultGrade.buildupRate
                        )
                      )
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = "রিসেট",
                    fontFamily = HindSiliguri,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = AkibukiColors.LightPrimary
                  )
                }
              }

              PhysicsSliderRow(
                label = "শুরুর তীক্ষ্ণতা",
                value = activePencil.taperStart,
                valueRange = 0f..0.42f,
                valueText = "${toBanglaDigits((activePencil.taperStart * 100).toInt())}%",
                onChange = { onUpdatePencilPhysics(activePencil.copy(taperStart = it)) }
              )
              PhysicsSliderRow(
                label = "শেষের তীক্ষ্ণতা",
                value = activePencil.taperEnd,
                valueRange = 0f..0.44f,
                valueText = "${toBanglaDigits((activePencil.taperEnd * 100).toInt())}%",
                onChange = { onUpdatePencilPhysics(activePencil.copy(taperEnd = it)) }
              )
              PhysicsSliderRow(
                label = "কাগজের খাঁজ",
                value = activePencil.toothSensitivity,
                valueRange = 0f..1f,
                valueText = "${toBanglaDigits((activePencil.toothSensitivity * 100).toInt())}%",
                onChange = { onUpdatePencilPhysics(activePencil.copy(toothSensitivity = it)) }
              )
              PhysicsSliderRow(
                label = "শেডিং জমাট",
                value = activePencil.buildupRate,
                valueRange = 0.20f..1f,
                valueText = "${toBanglaDigits((activePencil.buildupRate * 100).toInt())}%",
                onChange = { onUpdatePencilPhysics(activePencil.copy(buildupRate = it)) }
              )
              PhysicsInfoRow(
                label = "কাগজের ধরন",
                value = paperTexture.title
              )
            }
          }
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(1.dp)
          .background(AkibukiColors.LightBorder)
      )

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(68.dp)
          .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(
              Brush.sweepGradient(
                listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
              )
            )
            .border(2.dp, AkibukiColors.LightSurface, CircleShape)
            .clickable(onClick = onColorWheelClick),
          contentAlignment = Alignment.Center
        ) {
          Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(AkibukiColors.LightSurface))
        }

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(46.dp)
            .clip(CircleShape)
            .background(AkibukiColors.LightSurfaceSoft)
            .border(1.dp, AkibukiColors.LightBorder, CircleShape)
            .clickable(onClick = onDismiss),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }

        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(46.dp)
            .clip(CircleShape)
            .background(AkibukiColors.LightPrimary)
            .clickable(onClick = onDismiss),
          contentAlignment = Alignment.Center
        ) {
          Text("✓", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
fun BrushItemCard(
  name: String,
  badge: String,
  iconText: String,
  isSelected: Boolean,
  badgeColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(AkibukiRadii.Chip)
      .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
      .border(
        width = if (isSelected) 2.dp else 1.dp,
        color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
        shape = AkibukiRadii.Chip
      )
      .clickable(onClick = onClick)
      .padding(8.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Text(iconText, fontSize = 24.sp)
    Text(
      text = badge,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      color = badgeColor,
      maxLines = 1,
      modifier = Modifier.padding(top = 4.dp)
    )
    Text(
      text = name,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      color = AkibukiColors.LightSecondary,
      maxLines = 1
    )
  }
}

@Composable
fun PencilIconView(
  pencil: PencilGrade,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  Column(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .width(60.dp)
      .clip(AkibukiRadii.Chip)
      .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
      .border(
        width = if (isSelected) 2.dp else 1.dp,
        color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
        shape = AkibukiRadii.Chip
      )
      .clickable(onClick = onClick)
      .padding(vertical = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Canvas(modifier = Modifier.size(24.dp, 28.dp)) {
      val w = size.width
      val h = size.height
      val woodPath = Path()
      woodPath.moveTo(w * 0.15f, h)
      woodPath.lineTo(w * 0.5f, h * 0.3f)
      woodPath.lineTo(w * 0.85f, h)
      woodPath.close()
      drawPath(woodPath, Color(0xFFFDE68A))
      val leadPath = Path()
      leadPath.moveTo(w * 0.38f, h * 0.5f)
      leadPath.lineTo(w * 0.5f, h * 0.1f)
      leadPath.lineTo(w * 0.62f, h * 0.5f)
      leadPath.close()
      drawPath(leadPath, pencil.graphiteColor)
    }

    Box(
      modifier = Modifier
        .padding(top = 2.dp)
        .clip(RoundedCornerShape(4.dp))
        .background(if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightInk)
        .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
      Text(
        text = pencil.code,
        fontFamily = HindSiliguri,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        color = Color.White
      )
    }
  }
}

@Composable
private fun SpecialtyPencilCard(
  modifier: Modifier = Modifier,
  pencil: PencilGrade,
  label: String,
  paperTexture: PaperTextureType,
  isSelected: Boolean,
  badgeColor: Color,
  onClick: () -> Unit
) {
  Column(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(AkibukiRadii.Chip)
      .background(if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface)
      .border(
        width = if (isSelected) 2.dp else 1.dp,
        color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
        shape = AkibukiRadii.Chip
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 6.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(30.dp)
        .clip(RoundedCornerShape(6.dp))
        .background(AkibukiColors.LightBackground)
    ) {
      val w = size.width
      val h = size.height
      val steps = 18
      val pts = List(steps + 1) { i ->
        val t = i.toFloat() / steps.toFloat()
        val x = w * (0.10f + t * 0.80f)
        val y = h * (0.64f - 0.28f * sin(t * PI).toFloat() - t * 0.14f)
        val pressure = (0.20f + 0.78f * sin(t * PI).toFloat()).coerceIn(0.14f, 0.96f)
        StrokePoint(offset = Offset(x, y), pressure = pressure, timestampMs = i * 16L)
      }
      val sampleStroke = PencilStroke(
        id = "swatch_${pencil.code}",
        points = pts,
        color = pencil.graphiteColor,
        width = pencil.baseWidth.coerceIn(1.8f, 11.0f),
        opacity = pencil.baseOpacity.coerceIn(0.45f, 1.0f),
        pencilGrade = pencil.code,
        isEraser = false
      )
      drawIntoCanvas { c ->
        RealisticPencilEngine.drawStroke(
          canvas = c.nativeCanvas,
          stroke = sampleStroke,
          scale = 1f,
          layerAlpha = 1f,
          paperTexture = paperTexture
        )
      }
    }
    Text(
      text = pencil.code,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      fontWeight = FontWeight.Bold,
      color = badgeColor,
      modifier = Modifier.padding(top = 4.dp)
    )
    Text(
      text = label,
      fontFamily = HindSiliguri,
      fontSize = 11.sp,
      color = AkibukiColors.LightSecondary,
      maxLines = 1
    )
  }
}

@Composable
private fun PhysicsSliderRow(
  label: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  valueText: String,
  onChange: (Float) -> Unit
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(text = label, fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightInk, fontWeight = FontWeight.Medium)
      Text(text = valueText, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
    }
    Slider(
      value = value.coerceIn(valueRange.start, valueRange.endInclusive),
      onValueChange = onChange,
      valueRange = valueRange,
      colors = SliderDefaults.colors(
        thumbColor = AkibukiColors.LightPrimary,
        activeTrackColor = AkibukiColors.LightPrimary,
        inactiveTrackColor = AkibukiColors.LightBorder
      ),
      modifier = Modifier.fillMaxWidth()
    )
  }
}

@Composable
private fun QuickBrushChip(
  label: String,
  isSelected: Boolean,
  isFavorite: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (isSelected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
    border = BorderStroke(
      width = if (isSelected) 2.dp else 1.dp,
      color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder
    ),
    modifier = Modifier.height(48.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(start = 10.dp, end = 2.dp)
    ) {
      Text(
        text = label,
        fontFamily = HindSiliguri,
        fontSize = 12.sp,
        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
        color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      IconButton(onClick = onToggleFavorite) {
        Icon(
          imageVector = if (isFavorite) Icons.Default.Star else Icons.Default.StarOutline,
          contentDescription = "প্রিয় করুন",
          tint = if (isFavorite) AkibukiColors.LightAmber else AkibukiColors.LightSecondary,
          modifier = Modifier.size(16.dp)
        )
      }
    }
  }
}

@Composable
private fun PhysicsInfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(text = label, fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
    Text(
      text = value,
      fontFamily = HindSiliguri,
      fontSize = 12.sp,
      fontWeight = FontWeight.SemiBold,
      color = AkibukiColors.LightPrimary,
      maxLines = 1
    )
  }
}
