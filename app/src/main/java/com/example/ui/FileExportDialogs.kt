package com.example.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DraftEntity
import com.example.export.BatchExportManager
import com.example.model.BatchExportFormat
import com.example.model.BatchExportStatus
import com.example.model.FileExportFormat
import com.example.model.PdfPageSizePreset
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri

/**
 * Clean Bangla "রপ্তানি করুন" bottom sheet for exporting the current canvas or any saved draft
 * as PNG, JPG, Transparent PNG, single PDF, multi-page Album PDF, or layered PSD.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportFormatMenuSheet(
  targetTitle: String,
  isExporting: Boolean,
  lastResult: SingleFileExportResult?,
  onSelectFormat: (FileExportFormat, PdfPageSizePreset, Boolean) -> Unit,
  onOpenAlbumPdfBuilder: () -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  var selectedPdfSize by remember { mutableStateOf(PdfPageSizePreset.IMAGE_FIT) }
  var includePdfTitle by remember { mutableStateOf(true) }

  ModalBottomSheet(
    onDismissRequest = { if (!isExporting) onDismiss() },
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.SheetTop
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "রপ্তানি করুন",
            fontFamily = HindSiliguri,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk
          )
          Text(
            text = targetTitle,
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            color = AkibukiColors.LightSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(onClick = onDismiss, enabled = !isExporting) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightInk)
        }
      }

      if (isExporting) {
        Surface(
          shape = AkibukiRadii.Card,
          color = AkibukiColors.LightSurface,
          border = BorderStroke(1.dp, AkibukiColors.LightBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            CircularProgressIndicator(color = AkibukiColors.LightPrimary, modifier = Modifier.size(28.dp))
            Text(
              text = "ফাইল তৈরি হচ্ছে... অনুগ্রহ করে অপেক্ষা করুন",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightInk
            )
          }
        }
      }

      lastResult?.let { res ->
        Surface(
          shape = AkibukiRadii.Card,
          color = if (res.success) AkibukiColors.LightPrimaryContainer else AkibukiColors.RecordRedContainer,
          border = BorderStroke(
            1.dp,
            if (res.success) AkibukiColors.LightPrimary.copy(alpha = 0.35f) else AkibukiColors.RecordRed.copy(alpha = 0.35f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = if (res.success) Icons.Default.CheckCircle else Icons.Default.Close,
                contentDescription = null,
                tint = if (res.success) AkibukiColors.LightPrimary else AkibukiColors.RecordRed,
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = if (res.success) "রপ্তানি সফল: ${res.fileName}" else (res.errorBn ?: "রপ্তানি ব্যর্থ হয়েছে"),
                fontFamily = HindSiliguri,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = AkibukiColors.LightInk,
                modifier = Modifier.weight(1f)
              )
            }
            if (!res.noteBn.isNullOrBlank()) {
              Text(
                text = res.noteBn,
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                color = AkibukiColors.LightSecondary
              )
            }
            if (res.success && res.uri != null) {
              Button(
                onClick = { FileExportEngine.shareExportedFile(context, res.uri, res.mimeType, targetTitle) },
                colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
                shape = AkibukiRadii.Button,
                modifier = Modifier.heightIn(min = 48.dp).testTag("export_result_share_btn")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("শেয়ার করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 13.sp)
              }
            }
          }
        }
      }

      // Format rows
      ExportOptionCard(
        icon = Icons.Default.Image,
        iconBg = AkibukiColors.LightPrimaryContainer,
        iconTint = AkibukiColors.LightPrimary,
        title = "PNG ছবি",
        subtitle = "কাগজ ও ব্যাকগ্রাউন্ডসহ উচ্চমানের ছবি",
        enabled = !isExporting,
        tag = "export_format_png",
        onClick = { onSelectFormat(FileExportFormat.PNG, selectedPdfSize, includePdfTitle) }
      )
      ExportOptionCard(
        icon = Icons.Default.Wallpaper,
        iconBg = AkibukiColors.LightAmberContainer,
        iconTint = AkibukiColors.LightAmber,
        title = "JPG ছবি",
        subtitle = "কম সাইজের শেয়ার-বান্ধব ছবি",
        enabled = !isExporting,
        tag = "export_format_jpg",
        onClick = { onSelectFormat(FileExportFormat.JPG, selectedPdfSize, includePdfTitle) }
      )
      ExportOptionCard(
        icon = Icons.Default.Collections,
        iconBg = AkibukiColors.LightPrimaryContainer,
        iconTint = AkibukiColors.LightPrimary,
        title = "স্বচ্ছ ব্যাকগ্রাউন্ড PNG",
        subtitle = "কাগজ ছাড়া শুধু আঁকা — স্টিকার ও থাম্বনেইলের জন্য",
        enabled = !isExporting,
        tag = "export_format_transparent_png",
        onClick = { onSelectFormat(FileExportFormat.TRANSPARENT_PNG, selectedPdfSize, includePdfTitle) }
      )
      ExportOptionCard(
        icon = Icons.Default.Layers,
        iconBg = AkibukiColors.LightAmberContainer,
        iconTint = AkibukiColors.LightAmber,
        title = "PSD (লেয়ারসহ)",
        subtitle = "Photoshop, Krita ও Photopea-তে লেয়ার/গ্রুপসহ খুলবে",
        enabled = !isExporting,
        tag = "export_format_psd",
        onClick = { onSelectFormat(FileExportFormat.PSD, selectedPdfSize, includePdfTitle) }
      )

      // PDF section with page size & Bangla title toggle
      Surface(
        shape = AkibukiRadii.Card,
        color = AkibukiColors.LightSurface,
        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = AkibukiColors.RecordRed, modifier = Modifier.size(22.dp))
            Text("PDF অপশন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PdfPageSizePreset.values().forEach { preset ->
              val selected = preset == selectedPdfSize
              Surface(
                onClick = { selectedPdfSize = preset },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                modifier = Modifier.weight(1f).height(48.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    preset.labelBn,
                    fontFamily = HindSiliguri,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = if (selected) Color.White else AkibukiColors.LightInk
                  )
                }
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              "ছবির নিচে বাংলা শিরোনাম দেখান",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              color = AkibukiColors.LightInk
            )
            Switch(
              checked = includePdfTitle,
              onCheckedChange = { includePdfTitle = it },
              colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AkibukiColors.LightPrimary)
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { onSelectFormat(FileExportFormat.PDF_SINGLE, selectedPdfSize, includePdfTitle) },
              enabled = !isExporting,
              colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
              shape = AkibukiRadii.Button,
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_format_pdf_single")
            ) {
              Text("একক PDF", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = {
                onDismiss()
                onOpenAlbumPdfBuilder()
              },
              enabled = !isExporting,
              shape = AkibukiRadii.Button,
              border = BorderStroke(1.dp, AkibukiColors.LightPrimary),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("export_format_pdf_album")
            ) {
              Text("অ্যালবাম PDF", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ExportOptionCard(
  icon: ImageVector,
  iconBg: Color,
  iconTint: Color,
  title: String,
  subtitle: String,
  enabled: Boolean,
  tag: String,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = AkibukiRadii.Card,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    modifier = Modifier.fillMaxWidth().testTag(tag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(iconBg),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
        Text(subtitle, fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightSecondary)
      }
    }
  }
}

/**
 * Multi-page Album PDF builder allowing multi-draft selection, reordering pages (up/down),
 * page size preset, and optional Bangla title text under each artwork.
 */
@Composable
fun AlbumPdfBuilderDialog(
  allDrafts: List<DraftEntity>,
  initialSelectedIds: Set<String> = emptySet(),
  onStartAlbumExport: (orderedDrafts: List<DraftEntity>, title: String, pageSize: PdfPageSizePreset, includeTitles: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  val orderedList = remember(allDrafts) {
    mutableStateListOf<DraftEntity>().apply {
      val selectedFirst = allDrafts.filter { it.id in initialSelectedIds }
      val rest = allDrafts.filter { it.id !in initialSelectedIds }
      addAll(selectedFirst)
      addAll(rest)
    }
  }
  val selectedIds = remember {
    mutableStateListOf<String>().apply {
      if (initialSelectedIds.isNotEmpty()) addAll(initialSelectedIds)
      else allDrafts.firstOrNull()?.id?.let { add(it) }
    }
  }
  var albumTitle by remember { mutableStateOf("আঁকিবুঁকি অ্যালবাম") }
  var pageSize by remember { mutableStateOf(PdfPageSizePreset.A4) }
  var includeTitles by remember { mutableStateOf(true) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.Card,
    title = {
      Text("অ্যালবাম PDF তৈরি", fontFamily = HindSiliguri, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
    },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedTextField(
          value = albumTitle,
          onValueChange = { albumTitle = it },
          singleLine = true,
          label = { Text("অ্যালবামের নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PdfPageSizePreset.values().forEach { preset ->
            val sel = preset == pageSize
            Surface(
              onClick = { pageSize = preset },
              shape = RoundedCornerShape(10.dp),
              color = if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
              border = BorderStroke(1.dp, if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
              modifier = Modifier.weight(1f).height(48.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Text(preset.labelBn, fontFamily = HindSiliguri, fontSize = 11.sp, color = if (sel) Color.White else AkibukiColors.LightInk, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text("পৃষ্ঠার নিচে নাম লিখুন", fontFamily = HindSiliguri, fontSize = 13.sp, color = AkibukiColors.LightInk)
          Switch(checked = includeTitles, onCheckedChange = { includeTitles = it })
        }
        Text(
          "পৃষ্ঠার ক্রম (${toBanglaDigits(selectedIds.size)}টি নির্বাচিত):",
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightSecondary
        )
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 180.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          itemsIndexed(orderedList, key = { _, d -> d.id }) { idx, draft ->
            val checked = draft.id in selectedIds
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (checked) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
              border = BorderStroke(1.dp, if (checked) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Checkbox(
                  checked = checked,
                  onCheckedChange = { isChecked ->
                    if (isChecked && draft.id !in selectedIds) selectedIds.add(draft.id)
                    else if (!isChecked) selectedIds.remove(draft.id)
                  },
                  colors = CheckboxDefaults.colors(checkedColor = AkibukiColors.LightPrimary)
                )
                Text(
                  text = draft.title,
                  fontFamily = HindSiliguri,
                  fontSize = 13.sp,
                  fontWeight = FontWeight.Medium,
                  color = AkibukiColors.LightInk,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
                IconButton(
                  enabled = idx > 0,
                  onClick = {
                    val item = orderedList.removeAt(idx)
                    orderedList.add(idx - 1, item)
                  }
                ) {
                  Icon(Icons.Default.ArrowUpward, contentDescription = "উপরে নিন", modifier = Modifier.size(18.dp))
                }
                IconButton(
                  enabled = idx < orderedList.lastIndex,
                  onClick = {
                    val item = orderedList.removeAt(idx)
                    orderedList.add(idx + 1, item)
                  }
                ) {
                  Icon(Icons.Default.ArrowDownward, contentDescription = "নিচে নিন", modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val picked = orderedList.filter { it.id in selectedIds }
          if (picked.isNotEmpty()) {
            onStartAlbumExport(picked, albumTitle, pageSize, includeTitles)
            onDismiss()
          }
        },
        enabled = selectedIds.isNotEmpty(),
        colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
        shape = AkibukiRadii.Button,
        modifier = Modifier.heightIn(min = 48.dp)
      ) {
        Text("PDF তৈরি করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
      }
    }
  )
}

/**
 * Batch export dialog launched from multi-select mode in the Draft Gallery.
 * Displays format choice, destination folder picker, live progress, cancel, and summary.
 */
@Composable
fun BatchExportDialog(
  selectedDrafts: List<DraftEntity>,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val status by BatchExportManager.status.collectAsState()
  var format by remember { mutableStateOf(BatchExportFormat.PNG) }
  var pdfPageSize by remember { mutableStateOf(PdfPageSizePreset.A4) }
  var customFolderUri by remember { mutableStateOf<Uri?>(null) }

  val folderPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocumentTree()
  ) { uri ->
    if (uri != null) {
      customFolderUri = uri
    }
  }

  AlertDialog(
    onDismissRequest = {
      if (status !is BatchExportStatus.Running) {
        BatchExportManager.dismissStatus()
        onDismiss()
      }
    },
    containerColor = AkibukiColors.LightBackground,
    shape = AkibukiRadii.Card,
    title = {
      Text(
        text = "একসঙ্গে রপ্তানি (${toBanglaDigits(selectedDrafts.size)}টি)",
        fontFamily = HindSiliguri,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
    },
    text = {
      when (val st = status) {
        is BatchExportStatus.Running -> {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "${toBanglaDigits(st.total)}টির মধ্যে ${toBanglaDigits(st.current)}টি চলছে",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = st.currentTitle,
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            LinearProgressIndicator(
              progress = { st.fraction.coerceIn(0f, 1f) },
              color = AkibukiColors.LightPrimary,
              trackColor = AkibukiColors.LightSurfaceSoft,
              modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
            )
          }
        }
        is BatchExportStatus.Finished -> {
          Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = if (st.isCancelled) "ব্যাচ রপ্তানি বাতিল করা হয়েছে" else "ব্যাচ রপ্তানি সম্পন্ন হয়েছে",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "সফল: ${toBanglaDigits(st.successCount)}টি • ব্যর্থ: ${toBanglaDigits(st.failedCount)}টি",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              color = AkibukiColors.LightPrimary,
              fontWeight = FontWeight.SemiBold
            )
            Text(
              text = "অবস্থান: ${st.outputFolderLabel}",
              fontFamily = HindSiliguri,
              fontSize = 11.sp,
              color = AkibukiColors.LightSecondary
            )
            if (st.failures.isNotEmpty()) {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = AkibukiColors.RecordRedContainer,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  st.failures.take(5).forEach { f ->
                    Text(
                      text = "• ${f.draftTitle}: ${f.reasonBn}",
                      fontFamily = HindSiliguri,
                      fontSize = 11.sp,
                      color = AkibukiColors.RecordRed
                    )
                  }
                }
              }
            }
          }
        }
        BatchExportStatus.Idle -> {
          Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text("ফরম্যাট বাছাই করুন:", fontFamily = HindSiliguri, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightInk)
            BatchExportFormat.values().toList().chunked(2).forEach { pair ->
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { f ->
                  val sel = f == format
                  Surface(
                    onClick = { format = f },
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
                    border = BorderStroke(1.dp, if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                    modifier = Modifier.weight(1f).height(48.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        f.labelBn,
                        fontFamily = HindSiliguri,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (sel) Color.White else AkibukiColors.LightInk
                      )
                    }
                  }
                }
              }
            }
            if (format == BatchExportFormat.PDF_ALBUM) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PdfPageSizePreset.values().forEach { preset ->
                  val sel = preset == pdfPageSize
                  Surface(
                    onClick = { pdfPageSize = preset },
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
                    border = BorderStroke(1.dp, if (sel) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                    modifier = Modifier.weight(1f).height(48.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(preset.labelBn, fontFamily = HindSiliguri, fontSize = 11.sp, color = AkibukiColors.LightInk, fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }
            }
            OutlinedButton(
              onClick = { folderPicker.launch(null) },
              shape = AkibukiRadii.Button,
              border = BorderStroke(1.dp, AkibukiColors.LightBorder),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
              Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp), tint = AkibukiColors.LightPrimary)
              Spacer(Modifier.width(6.dp))
              Text(
                text = if (customFolderUri != null) "কাস্টম ফোল্ডার নির্বাচিত" else "ফোল্ডার: Pictures/mahfujdrawing/Batch",
                fontFamily = HindSiliguri,
                fontSize = 12.sp,
                color = AkibukiColors.LightInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    },
    confirmButton = {
      when (val st = status) {
        is BatchExportStatus.Running -> {
          Button(
            onClick = { BatchExportManager.cancelBatch() },
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
            shape = AkibukiRadii.Button,
            modifier = Modifier.heightIn(min = 48.dp).testTag("batch_cancel_btn")
          ) {
            Text("বাতিল করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
          }
        }
        is BatchExportStatus.Finished -> {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!st.primaryUriString.isNullOrBlank()) {
              OutlinedButton(
                onClick = {
                  FileExportEngine.shareExportedFile(context, Uri.parse(st.primaryUriString), st.primaryMimeType, "আঁকিবুঁকি ব্যাচ")
                },
                shape = AkibukiRadii.Button
              ) {
                Text("শেয়ার", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
              }
            }
            Button(
              onClick = {
                BatchExportManager.dismissStatus()
                onDismiss()
              },
              colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
              shape = AkibukiRadii.Button
            ) {
              Text("ঠিক আছে", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
            }
          }
        }
        BatchExportStatus.Idle -> {
          Button(
            onClick = {
              BatchExportManager.startBatchExport(
                context = context,
                drafts = selectedDrafts,
                format = format,
                pdfPageSize = pdfPageSize,
                includePdfTitles = true,
                customTreeUri = customFolderUri
              )
            },
            colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
            shape = AkibukiRadii.Button,
            modifier = Modifier.heightIn(min = 48.dp).testTag("batch_start_btn")
          ) {
            Text("শুরু করুন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold)
          }
        }
      }
    },
    dismissButton = {
      if (status is BatchExportStatus.Idle) {
        TextButton(onClick = onDismiss) {
          Text("বাতিল", fontFamily = HindSiliguri, color = AkibukiColors.LightSecondary)
        }
      }
    }
  )
}
