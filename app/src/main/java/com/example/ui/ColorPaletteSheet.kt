package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.model.ColorPalette
import com.example.model.HarmonyKind
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class ExtractableImageSource(
  val id: String,
  val labelBn: String,
  val bitmap: Bitmap
)

/**
 * Tabbed content inside ColorQuickSheet for Phase 3A:
 * - "আমার প্যালেট" (manage palettes, built-ins, hex copy, import/export JSON/TXT)
 * - "ছবি থেকে" (offline dominant color extraction from gallery, PiP ref, or scanned layers)
 * - "রঙের মিল" (color wheel harmony visualizer + one-tap save as palette)
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun MyPalettesTabContent(
  currentColor: Color,
  palettes: List<ColorPalette>,
  onUpdatePalettes: (List<ColorPalette>) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismissSheet: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var selectedPaletteId by remember(palettes.size) {
    mutableStateOf(palettes.firstOrNull()?.id ?: ColorPaletteManager.BUILT_IN_PALETTES.first().id)
  }
  val activePalette = palettes.find { it.id == selectedPaletteId } ?: palettes.first()

  var showCreateDialog by remember { mutableStateOf(false) }
  var createName by remember { mutableStateOf("") }
  var renameTarget by remember { mutableStateOf<ColorPalette?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<ColorPalette?>(null) }
  var swatchInspectTarget by remember { mutableStateOf<Pair<Int, Int>?>(null) } // index to argb
  var importErrorText by remember { mutableStateOf<String?>(null) }

  // Export palettes JSON via SAF CreateDocument
  val exportJsonLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) {
      scope.launch(Dispatchers.IO) {
        try {
          val exportList = palettes.filter { !it.isBuiltIn }.ifEmpty { palettes }
          val json = ColorPaletteManager.exportPalettesToJson(exportList)
          context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(json.toByteArray(Charsets.UTF_8))
          }
          withContext(Dispatchers.Main) {
            Toast.makeText(context, "প্যালেট JSON সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
          }
        } catch (_: Exception) {
          withContext(Dispatchers.Main) {
            Toast.makeText(context, "প্যালেট এক্সপোর্ট করা যায়নি", Toast.LENGTH_SHORT).show()
          }
        }
      }
    }
  }

  // Import palettes JSON or TXT hex-list
  val importLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      scope.launch(Dispatchers.IO) {
        try {
          val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
          if (text == null) {
            withContext(Dispatchers.Main) {
              importErrorText = "ফাইলটি খোলা যায়নি।"
            }
            return@launch
          }
          when (val result = ColorPaletteManager.importPalettesFromText(text)) {
            is PaletteImportResult.Success -> {
              val merged = ColorPaletteManager.mergePalettes(palettes, result.palettes)
              withContext(Dispatchers.Main) {
                onUpdatePalettes(merged)
                selectedPaletteId = merged.last().id
                Toast.makeText(
                  context,
                  "${toBanglaDigits(result.palettes.size)}টি প্যালেট যুক্ত হয়েছে",
                  Toast.LENGTH_SHORT
                ).show()
              }
            }
            is PaletteImportResult.Error -> {
              withContext(Dispatchers.Main) {
                importErrorText = result.messageBn
              }
            }
          }
        } catch (_: Exception) {
          withContext(Dispatchers.Main) {
            importErrorText = "ফাইল পড়তে সমস্যা হয়েছে। সঠিক JSON বা হেক্স ফাইল দিন।"
          }
        }
      }
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Palette selector pills + Create
    LazyRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      items(palettes, key = { it.id }) { pal ->
        val selected = pal.id == activePalette.id
        Surface(
          onClick = { selectedPaletteId = pal.id },
          shape = RoundedCornerShape(20.dp),
          color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
          border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("palette_chip_${pal.id}")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Mini 2-color dot preview
            Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
              pal.colorsArgb.take(2).forEach { c ->
                Box(
                  modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(c))
                    .border(1.dp, Color.White, CircleShape)
                )
              }
            }
            Text(
              text = pal.name,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = if (selected) Color.White else AkibukiColors.LightInk,
              maxLines = 1
            )
          }
        }
      }
      item {
        OutlinedButton(
          onClick = {
            createName = ""
            showCreateDialog = true
          },
          shape = RoundedCornerShape(20.dp),
          border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
          modifier = Modifier.heightIn(min = 48.dp).testTag("palette_create_btn")
        ) {
          Icon(Icons.Default.Add, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("নতুন", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
        }
      }
    }

    // Active palette header + actions
    Surface(
      shape = AkibukiRadii.Card,
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier.padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = activePalette.name,
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = if (activePalette.isBuiltIn) {
                "বিল্ট-ইন প্যালেট • ${toBanglaDigits(activePalette.colorsArgb.size)} রঙ"
              } else {
                "${toBanglaDigits(activePalette.colorsArgb.size)} রঙ • দীর্ঘ চেপে হেক্স/মুছুন"
              },
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.LightSecondary
            )
          }
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (!activePalette.isBuiltIn) {
              IconButton(
                onClick = {
                  renameTarget = activePalette
                  renameText = activePalette.name
                },
                modifier = Modifier.testTag("palette_rename_btn")
              ) {
                Icon(Icons.Default.Edit, contentDescription = "নাম বদলান", tint = AkibukiColors.LightInk, modifier = Modifier.size(18.dp))
              }
            }
            IconButton(
              onClick = {
                val (next, copy) = ColorPaletteManager.duplicatePalette(palettes, activePalette.id)
                onUpdatePalettes(next)
                copy?.let { selectedPaletteId = it.id }
                Toast.makeText(context, "প্যালেট কপি হয়েছে", Toast.LENGTH_SHORT).show()
              },
              modifier = Modifier.testTag("palette_duplicate_btn")
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "কপি করুন", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
            }
            if (!activePalette.isBuiltIn) {
              IconButton(
                onClick = { deleteTarget = activePalette },
                modifier = Modifier.testTag("palette_delete_btn")
              ) {
                Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = AkibukiColors.RecordRed, modifier = Modifier.size(18.dp))
              }
            }
          }
        }

        // Swatches grid
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          activePalette.colorsArgb.forEachIndexed { idx, argb ->
            val color = Color(argb)
            val isSelected = (argb and 0xFFFFFF) == (currentColor.toArgb() and 0xFFFFFF)
            Box(
              modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(
                  width = if (isSelected) 3.dp else 1.dp,
                  color = if (isSelected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder,
                  shape = CircleShape
                )
                .padding(4.dp)
                .clip(CircleShape)
                .background(color)
                .combinedClickable(
                  onClick = {
                    onSelectColor(color)
                    onDismissSheet()
                  },
                  onLongClick = {
                    swatchInspectTarget = idx to argb
                  }
                )
            )
          }

          if (!activePalette.isBuiltIn) {
            Surface(
              onClick = {
                val updated = ColorPaletteManager.addColorToPalette(palettes, activePalette.id, currentColor.toArgb())
                onUpdatePalettes(updated)
                Toast.makeText(context, "বর্তমান রঙ যোগ হয়েছে", Toast.LENGTH_SHORT).show()
              },
              shape = CircleShape,
              color = AkibukiColors.LightPrimaryContainer,
              border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
              modifier = Modifier.size(48.dp).testTag("palette_add_current_color_btn")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Add, contentDescription = "বর্তমান রঙ যোগ করুন", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(20.dp))
              }
            }
          }
        }
      }
    }

    // Import / Export / Share row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      OutlinedButton(
        onClick = {
          importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        },
        shape = AkibukiRadii.Button,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("palette_import_btn")
      ) {
        Icon(Icons.Default.FileUpload, contentDescription = null, tint = AkibukiColors.LightInk, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("ইমপোর্ট", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
      }
      OutlinedButton(
        onClick = {
          val safeName = CanvasExportRenderer.sanitizeBanglaFileName(activePalette.name, "json")
          exportJsonLauncher.launch(safeName)
        },
        shape = AkibukiRadii.Button,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("palette_export_btn")
      ) {
        Icon(Icons.Default.FileDownload, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("এক্সপোর্ট JSON", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
      }
      IconButton(
        onClick = {
          sharePaletteJson(context, listOf(activePalette))
        },
        modifier = Modifier
          .size(48.dp)
          .clip(AkibukiRadii.Button)
          .background(AkibukiColors.LightPrimaryContainer)
      ) {
        Icon(Icons.Default.ContentCopy, contentDescription = "প্যালেট শেয়ার করুন", tint = AkibukiColors.LightPrimary, modifier = Modifier.size(18.dp))
      }
    }
  }

  // Create palette dialog
  if (showCreateDialog) {
    AlertDialog(
      onDismissRequest = { showCreateDialog = false },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("নতুন প্যালেট তৈরি", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
      text = {
        OutlinedTextField(
          value = createName,
          onValueChange = { createName = it },
          singleLine = true,
          label = { Text("প্যালেটের নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary
          ),
          modifier = Modifier.fillMaxWidth().testTag("palette_name_input")
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val (next, created) = ColorPaletteManager.createPalette(palettes, createName, listOf(currentColor.toArgb()))
            onUpdatePalettes(next)
            selectedPaletteId = created.id
            showCreateDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("তৈরি করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCreateDialog = false }) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  // Rename dialog
  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("প্যালেটের নাম বদলান", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("নতুন নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdatePalettes(ColorPaletteManager.renamePalette(palettes, target.id, renameText))
            renameTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("সংরক্ষণ", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  // Delete confirm dialog
  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("প্যালেট মুছবেন?", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 17.sp) },
      text = {
        Text(
          "“${target.name}” প্যালেটটি স্থায়ীভাবে মুছে যাবে।",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val next = ColorPaletteManager.deletePalette(palettes, target.id)
            onUpdatePalettes(next)
            selectedPaletteId = next.first().id
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          shape = AkibukiRadii.Button
        ) {
          Text("মুছুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { deleteTarget = null }) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  // Long-press swatch inspect: Hex copy + Remove
  swatchInspectTarget?.let { (idx, argb) ->
    val hex = ColorPaletteManager.formatHex(argb)
    AlertDialog(
      onDismissRequest = { swatchInspectTarget = null },
      containerColor = AkibukiColors.LightSurface,
      title = {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .background(Color(argb))
              .border(1.dp, AkibukiColors.LightBorder, CircleShape)
          )
          Text(hex, fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
      },
      text = {
        Text(
          "এই রঙের হেক্স কোড কপি করুন অথবা প্যালেট থেকে সরান।",
          fontFamily = HindSiliguri,
          fontSize = 13.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Color Hex", hex))
            Toast.makeText(context, "$hex কপি হয়েছে", Toast.LENGTH_SHORT).show()
            swatchInspectTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button,
          modifier = Modifier.testTag("swatch_copy_hex_btn")
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("কপি করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (!activePalette.isBuiltIn) {
            TextButton(
              onClick = {
                onUpdatePalettes(ColorPaletteManager.removeColorFromPalette(palettes, activePalette.id, idx))
                swatchInspectTarget = null
              }
            ) {
              Text("সরান", fontFamily = HindSiliguri, color = AkibukiColors.RecordRed, fontWeight = FontWeight.Bold)
            }
          }
          TextButton(onClick = { swatchInspectTarget = null }) {
            Text("বন্ধ", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
          }
        }
      }
    )
  }

  importErrorText?.let { err ->
    AlertDialog(
      onDismissRequest = { importErrorText = null },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("ইমপোর্ট করা যায়নি", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, color = AkibukiColors.RecordRed) },
      text = { Text(err, fontFamily = HindSiliguri, fontSize = 14.sp, color = AkibukiColors.LightInk) },
      confirmButton = {
        Button(
          onClick = { importErrorText = null },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("ঠিক আছে", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      }
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExtractFromImageTabContent(
  availableSources: List<ExtractableImageSource>,
  palettes: List<ColorPalette>,
  onUpdatePalettes: (List<ColorPalette>) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismissSheet: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var sourceBitmap by remember { mutableStateOf<Bitmap?>(availableSources.firstOrNull()?.bitmap) }
  var sourceName by remember { mutableStateOf(availableSources.firstOrNull()?.labelBn ?: "") }
  var colorCount by remember { mutableIntStateOf(8) }
  var extractedColors by remember { mutableStateOf<List<Int>>(emptyList()) }
  var isExtracting by remember { mutableStateOf(false) }
  var saveName by remember { mutableStateOf("") }
  var showSaveDialog by remember { mutableStateOf(false) }
  var showAppendDialog by remember { mutableStateOf(false) }

  val galleryPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch(Dispatchers.IO) {
        try {
          val bmp = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
          }
          if (bmp != null) {
            withContext(Dispatchers.Main) {
              sourceBitmap = bmp
              sourceName = "গ্যালারির ছবি"
            }
          } else {
            withContext(Dispatchers.Main) {
              Toast.makeText(context, "ছবিটি খোলা যায়নি", Toast.LENGTH_SHORT).show()
            }
          }
        } catch (_: Exception) {
          withContext(Dispatchers.Main) {
            Toast.makeText(context, "ছবিটি পড়তে সমস্যা হয়েছে", Toast.LENGTH_SHORT).show()
          }
        }
      }
    }
  }

  LaunchedEffect(sourceBitmap, colorCount) {
    val bmp = sourceBitmap ?: return@LaunchedEffect
    isExtracting = true
    val result = withContext(Dispatchers.Default) {
      ColorPaletteManager.extractDominantColors(bmp, colorCount)
    }
    extractedColors = result
    isExtracting = false
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text(
      text = "ছবি থেকে রঙ নিন (অফলাইন)",
      fontFamily = HindSiliguri,
      fontSize = 13.sp,
      fontWeight = FontWeight.Bold,
      color = AkibukiColors.LightInk
    )

    // Source selector row
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      item {
        OutlinedButton(
          onClick = {
            galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          shape = RoundedCornerShape(14.dp),
          border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
          modifier = Modifier.heightIn(min = 48.dp).testTag("extract_pick_photo_btn")
        ) {
          Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("গ্যালারি থেকে", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
        }
      }
      items(availableSources, key = { it.id }) { src ->
        val selected = sourceBitmap === src.bitmap
        Surface(
          onClick = {
            sourceBitmap = src.bitmap
            sourceName = src.labelBn
          },
          shape = RoundedCornerShape(14.dp),
          color = if (selected) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
          border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = if (src.id.startsWith("pip")) Icons.Default.Image else Icons.Default.Layers,
              contentDescription = null,
              tint = AkibukiColors.LightPrimary,
              modifier = Modifier.size(16.dp)
            )
            Text(src.labelBn, fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightInk, maxLines = 1)
          }
        }
      }
    }

    // Preview + slider
    val currentBmp = sourceBitmap
    if (currentBmp != null) {
      Surface(
        shape = AkibukiRadii.Card,
        color = AkibukiColors.LightSurface,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Image(
              bitmap = currentBmp.asImageBitmap(),
              contentDescription = sourceName,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, AkibukiColors.LightBorder, RoundedCornerShape(10.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "রঙের সংখ্যা: ${toBanglaDigits(colorCount)}",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightInk
              )
              Slider(
                value = colorCount.toFloat(),
                onValueChange = { colorCount = it.roundToInt().coerceIn(5, 12) },
                valueRange = 5f..12f,
                steps = 6,
                colors = SliderDefaults.colors(
                  thumbColor = AkibukiColors.LightPrimary,
                  activeTrackColor = AkibukiColors.LightPrimary
                ),
                modifier = Modifier.testTag("extract_count_slider")
              )
            }
          }

          if (isExtracting) {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(color = AkibukiColors.LightPrimary, modifier = Modifier.size(28.dp))
            }
          } else {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              extractedColors.forEach { argb ->
                Box(
                  modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .clickable {
                      onSelectColor(Color(argb))
                      onDismissSheet()
                    }
                )
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = {
                  saveName = if (sourceName.isNotBlank()) "$sourceName রঙ" else "ছবির প্যালেট"
                  showSaveDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
                shape = AkibukiRadii.Button,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("extract_save_new_btn")
              ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("নতুন প্যালেট", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              val editablePalettes = palettes.filter { !it.isBuiltIn }
              if (editablePalettes.isNotEmpty()) {
                OutlinedButton(
                  onClick = { showAppendDialog = true },
                  shape = AkibukiRadii.Button,
                  border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                  Icon(Icons.Default.Add, contentDescription = null, tint = AkibukiColors.LightPrimary, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("প্যালেটে যোগ", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
                }
              }
            }
          }
        }
      }
    } else {
      Surface(
        shape = AkibukiRadii.Card,
        color = AkibukiColors.LightSurfaceSoft,
        modifier = Modifier.fillMaxWidth()
      ) {
        Text(
          text = "উপরের “গ্যালারি থেকে” বাটনে চাপ দিয়ে যেকোনো ছবি বাছাই করুন অথবা রেফারেন্স/স্ক্যান লেয়ার থেকে রঙ নিন।",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          color = AkibukiColors.LightSecondary,
          modifier = Modifier.padding(16.dp)
        )
      }
    }
  }

  if (showSaveDialog) {
    AlertDialog(
      onDismissRequest = { showSaveDialog = false },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("নতুন প্যালেট সংরক্ষণ", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold) },
      text = {
        OutlinedTextField(
          value = saveName,
          onValueChange = { saveName = it },
          singleLine = true,
          label = { Text("প্যালেটের নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          modifier = Modifier.fillMaxWidth()
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val (next, _) = ColorPaletteManager.createPalette(palettes, saveName, extractedColors)
            onUpdatePalettes(next)
            showSaveDialog = false
            Toast.makeText(context, "নতুন প্যালেট সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("সংরক্ষণ", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSaveDialog = false }) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  if (showAppendDialog) {
    val editable = palettes.filter { !it.isBuiltIn }
    AlertDialog(
      onDismissRequest = { showAppendDialog = false },
      containerColor = AkibukiColors.LightSurface,
      title = { Text("কোন প্যালেটে যোগ করবেন?", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          editable.forEach { pal ->
            Surface(
              onClick = {
                var updated = palettes
                extractedColors.forEach { argb ->
                  updated = ColorPaletteManager.addColorToPalette(updated, pal.id, argb)
                }
                onUpdatePalettes(updated)
                showAppendDialog = false
                Toast.makeText(context, "${pal.name}-এ রঙ যোগ হয়েছে", Toast.LENGTH_SHORT).show()
              },
              shape = RoundedCornerShape(12.dp),
              color = AkibukiColors.LightSurfaceSoft,
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
              Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(pal.name, fontFamily = HindSiliguri, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showAppendDialog = false }) {
          Text("বন্ধ", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }
}

@Composable
fun ColorHarmonyTabContent(
  currentColor: Color,
  palettes: List<ColorPalette>,
  onUpdatePalettes: (List<ColorPalette>) -> Unit,
  onSelectColor: (Color) -> Unit,
  onDismissSheet: () -> Unit
) {
  val context = LocalContext.current
  var selectedKind by remember { mutableStateOf(HarmonyKind.COMPLEMENTARY) }
  val harmonyColors = remember(currentColor, selectedKind) {
    ColorPaletteManager.computeHarmony(currentColor.toArgb(), selectedKind)
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      items(HarmonyKind.values()) { kind ->
        val selected = kind == selectedKind
        Surface(
          onClick = { selectedKind = kind },
          shape = RoundedCornerShape(18.dp),
          color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
          border = BorderStroke(1.dp, if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
          modifier = Modifier.heightIn(min = 48.dp).testTag("harmony_chip_${kind.name}")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
              text = kind.labelBn,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
              color = if (selected) Color.White else AkibukiColors.LightInk
            )
          }
        }
      }
    }

    // Mini color wheel visualization showing harmony points
    Surface(
      shape = AkibukiRadii.Card,
      color = AkibukiColors.LightSurface,
      border = BorderStroke(1.dp, AkibukiColors.LightBorder),
      modifier = Modifier.fillMaxWidth()
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        Canvas(modifier = Modifier.size(116.dp)) {
          val center = Offset(size.width / 2f, size.height / 2f)
          val radius = size.minDimension / 2f - 10f
          drawCircle(
            brush = Brush.sweepGradient(
              listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red),
              center = center
            ),
            radius = radius,
            center = center,
            style = Stroke(width = 14f)
          )
          // Plot harmony nodes + connecting lines
          val hsv = FloatArray(3)
          val points = harmonyColors.map { argb ->
            ColorPaletteManager.rgbToHsvPure((argb ushr 16) and 0xFF, (argb ushr 8) and 0xFF, argb and 0xFF, hsv)
            val rad = Math.toRadians(hsv[0].toDouble())
            val rPlot = radius * hsv[1].coerceIn(0.25f, 1f)
            Offset(center.x + cos(rad).toFloat() * rPlot, center.y + sin(rad).toFloat() * rPlot) to Color(argb)
          }
          if (points.size >= 2) {
            for (i in 0 until points.size - 1) {
              drawLine(
                color = AkibukiColors.LightInk.copy(alpha = 0.32f),
                start = points[i].first,
                end = points[i + 1].first,
                strokeWidth = 2f
              )
            }
          }
          points.forEachIndexed { idx, (pt, c) ->
            val dotR = if (idx == 0) 9f else 7f
            drawCircle(color = c, radius = dotR, center = pt)
            drawCircle(color = Color.White, radius = dotR, center = pt, style = Stroke(width = 2.5f))
            drawCircle(color = AkibukiColors.LightInk.copy(alpha = 0.5f), radius = dotR + 1f, center = pt, style = Stroke(width = 1f))
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Text(
            text = selectedKind.labelBn,
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(harmonyColors) { argb ->
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .border(1.dp, AkibukiColors.LightBorder, CircleShape)
                  .padding(4.dp)
                  .clip(CircleShape)
                  .background(Color(argb))
                  .clickable {
                    onSelectColor(Color(argb))
                    onDismissSheet()
                  }
              )
            }
          }
        }
      }
    }

    Button(
      onClick = {
        val hexBase = ColorPaletteManager.formatHex(currentColor.toArgb())
        val (next, _) = ColorPaletteManager.createPalette(palettes, "${selectedKind.labelBn} $hexBase", harmonyColors)
        onUpdatePalettes(next)
        Toast.makeText(context, "“${selectedKind.labelBn}” প্যালেট সংরক্ষিত হয়েছে", Toast.LENGTH_SHORT).show()
      },
      colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
      shape = AkibukiRadii.Button,
      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("harmony_save_palette_btn")
    ) {
      Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("প্যালেট হিসেবে সেভ করুন", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
  }
}

private fun sharePaletteJson(context: Context, palettes: List<ColorPalette>) {
  try {
    val json = ColorPaletteManager.exportPalettesToJson(palettes)
    val shareDir = File(context.cacheDir, "shared_palettes").apply { mkdirs() }
    val name = CanvasExportRenderer.sanitizeBanglaFileName(palettes.firstOrNull()?.name ?: "palettes", "json")
    val file = File(shareDir, name)
    file.writeText(json, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent.createChooser(
      Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      },
      "প্যালেট শেয়ার করুন"
    )
    context.startActivity(intent)
  } catch (_: Exception) {
    Toast.makeText(context, "প্যালেট শেয়ার করা যায়নি", Toast.LENGTH_SHORT).show()
  }
}
