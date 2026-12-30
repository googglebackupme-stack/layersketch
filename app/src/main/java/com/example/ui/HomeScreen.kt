package com.example.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.ui.res.painterResource
import com.example.R
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DraftEntity
import com.example.data.ExportedVideoItem
import com.example.model.CanvasSize
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Concept C — Warm cream Home / Library screen ("আঁকিবুঁকি").
 * Built purely with real Compose components (zero screenshots/generated backgrounds).
 * Never displays fake drafts or videos; shows friendly Bangla empty states instead.
 */
@Composable
fun HomeScreen(
  drafts: List<DraftEntity>,
  exportedVideos: List<ExportedVideoItem>,
  onStartNewCanvas: () -> Unit,
  onStartFormatCanvas: (CanvasSize, String) -> Unit,
  onOpenDraft: (DraftEntity) -> Unit,
  onRenameDraft: (DraftEntity, String) -> Unit,
  onDuplicateDraft: (DraftEntity) -> Unit,
  onDeleteDraft: (DraftEntity) -> Unit,
  onSeeAllDrafts: () -> Unit,
  onShareExportedVideo: (ExportedVideoItem) -> Unit,
  onOpenCreatorTab: () -> Unit,
  onOpenDrawTab: () -> Unit,
  onOpenSettings: () -> Unit,
  onScanSketch: () -> Unit = {},
  onOpenBoardClass: () -> Unit = {},
  onExportDraft: (DraftEntity) -> Unit = {},
  modifier: Modifier = Modifier
) {
  var renameTarget by remember { mutableStateOf<DraftEntity?>(null) }
  var renameText by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<DraftEntity?>(null) }

  val recentDrafts = remember(drafts) { drafts.take(4) }
  val draftRows = remember(recentDrafts) { recentDrafts.chunked(2) }
  val recentVideos = remember(exportedVideos) { exportedVideos.take(4) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(AkibukiColors.LightBackground)
  ) {
    Column(modifier = Modifier.fillMaxSize()) {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        // 1. Brand Header
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Column {
                Image(
                  painter = painterResource(id = R.drawable.logo_akibuki_green),
                  contentDescription = "আঁকিবুঁকি",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier
                    .height(42.dp)
                    .testTag("home_akibuki_logo")
                )
                Text(
                  text = "আঁকা ও ক্যালিগ্রাফি ভিডিও",
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  color = AkibukiColors.LightSecondary
                )
              }
            }

            Surface(
              onClick = onOpenSettings,
              shape = CircleShape,
              color = AkibukiColors.LightSurface,
              border = BorderStroke(1.dp, AkibukiColors.LightBorder),
              modifier = Modifier.size(48.dp).testTag("home_settings_btn")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Default.Settings,
                  contentDescription = "সেটিংস খুলুন",
                  tint = AkibukiColors.LightInk,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
          }
        }

        // 2. Greeting + Headline
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .padding(top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "আসসালামু আলাইকুম,",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.SemiBold,
              color = AkibukiColors.LightAmber
            )
            Text(
              text = "আজ কী আঁকবেন?",
              fontFamily = HindSiliguri,
              fontSize = 24.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = "আপনার সৃজনশীল যাত্রা শুরু হোক",
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }

        // 3. Large Primary CTA Button ("নতুন আঁকা শুরু করুন")
        item {
          Surface(
            onClick = onStartNewCanvas,
            shape = AkibukiRadii.Button,
            color = AkibukiColors.LightPrimary,
            shadowElevation = 3.dp,
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .height(60.dp)
              .testTag("home_new_canvas_btn")
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.horizontalGradient(
                    listOf(AkibukiColors.LightPrimary, AkibukiColors.LightPrimaryDark)
                  )
                )
                .padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = AkibukiColors.LightPrimary,
                    modifier = Modifier.size(22.dp)
                  )
                }
                Text(
                  text = "নতুন আঁকা শুরু করুন",
                  fontFamily = HindSiliguri,
                  fontSize = 17.sp,
                  fontWeight = FontWeight.Bold,
                  color = Color.White
                )
              }
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }

        // 3b. Offline Paper Sketch Scanner Entry ("কাগজ স্ক্যান করুন")
        item {
          OutlinedButton(
            onClick = onScanSketch,
            shape = AkibukiRadii.Button,
            border = BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.55f)),
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .height(48.dp)
              .testTag("home_scan_sketch_btn")
          ) {
            Icon(
              imageVector = Icons.Default.DocumentScanner,
              contentDescription = null,
              tint = AkibukiColors.LightPrimary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text = "কাগজ স্ক্যান করুন",
              fontFamily = HindSiliguri,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightPrimary
            )
          }
          Spacer(Modifier.height(10.dp))
          Surface(
            onClick = onOpenBoardClass,
            shape = RoundedCornerShape(14.dp),
            color = AkibukiColors.LightPrimaryContainer,
            border = BorderStroke(1.dp, AkibukiColors.LightPrimary.copy(alpha = 0.28f)),
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp)
              .height(54.dp)
              .testTag("home_board_class_btn")
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(AkibukiColors.LightPrimary),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Default.School,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
                Column {
                  Text(
                    text = "বোর্ড ক্লাস",
                    fontFamily = HindSiliguri,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = AkibukiColors.LightPrimary
                  )
                  Text(
                    text = "চকবোর্ড, সাদাবোর্ড, খাতা ও ক্যালিগ্রাফি পাঠ",
                    fontFamily = HindSiliguri,
                    fontSize = 11.sp,
                    color = AkibukiColors.LightSecondary
                  )
                }
              }
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = AkibukiColors.LightPrimary
              )
            }
          }
        }

        // 4. Three Equal Format Cards (Reels 9:16, YouTube 16:9, পোস্ট 4:5)
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 600.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            HomeFormatCard(
              title = "Reels",
              ratioLabel = "9:16",
              frameWidthDp = 22,
              frameHeightDp = 36,
              tint = AkibukiColors.LightPrimary,
              tintBg = AkibukiColors.LightPrimaryContainer,
              onClick = {
                onStartFormatCanvas(
                  CanvasSize("Reels (9:16)", 1080f, 1920f, "1080 × 1920 (9:16)"),
                  "Reels ক্যানভাস"
                )
              },
              modifier = Modifier.weight(1f).testTag("home_format_reels")
            )
            HomeFormatCard(
              title = "YouTube",
              ratioLabel = "16:9",
              frameWidthDp = 38,
              frameHeightDp = 22,
              tint = AkibukiColors.LightAmber,
              tintBg = AkibukiColors.LightAmberContainer,
              onClick = {
                onStartFormatCanvas(
                  CanvasSize("YouTube (16:9)", 1920f, 1080f, "1920 × 1080 (16:9)"),
                  "YouTube ক্যানভাস"
                )
              },
              modifier = Modifier.weight(1f).testTag("home_format_youtube")
            )
            HomeFormatCard(
              title = "পোস্ট",
              ratioLabel = "4:5",
              frameWidthDp = 28,
              frameHeightDp = 34,
              tint = AkibukiColors.LightInk,
              tintBg = AkibukiColors.LightSurfaceSoft,
              onClick = {
                onStartFormatCanvas(
                  CanvasSize("পোস্ট (4:5)", 1080f, 1350f, "1080 × 1350 (4:5)"),
                  "পোস্ট ক্যানভাস"
                )
              },
              modifier = Modifier.weight(1f).testTag("home_format_post")
            )
          }
        }

        // 5. "সাম্প্রতিক কাজ" Section Header
        item {
          HomeSectionHeader(
            title = "সাম্প্রতিক কাজ",
            actionLabel = if (drafts.isNotEmpty()) "সব দেখুন" else null,
            onActionClick = onSeeAllDrafts,
            actionTag = "home_see_all_drafts",
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
          )
        }

        // Real Draft Cards (2-column grid) or Honest Empty State
        if (drafts.isEmpty()) {
          item {
            HomeEmptyCard(
              icon = Icons.Default.Brush,
              title = "এখনো কোনো আঁকা জমা নেই — প্রথম কাজটি শুরু করুন।",
              subtitle = "",
              actionLabel = "নতুন আঁকা শুরু করুন",
              onActionClick = onStartNewCanvas,
              modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
          }
        } else {
          items(draftRows, key = { row -> row.joinToString("-") { it.id } }) { row ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              row.forEach { draft ->
                HomeDraftCard(
                  draft = draft,
                  onOpen = { onOpenDraft(draft) },
                  onRename = {
                    renameTarget = draft
                    renameText = draft.title
                  },
                  onDuplicate = { onDuplicateDraft(draft) },
                  onDelete = { deleteTarget = draft },
                  onExport = { onExportDraft(draft) },
                  modifier = Modifier.weight(1f)
                )
              }
              if (row.size == 1) {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }

        // 6. "তৈরি ভিডিও" Section Header
        item {
          HomeSectionHeader(
            title = "তৈরি ভিডিও",
            actionLabel = "ভিডিও স্টুডিও",
            onActionClick = onOpenCreatorTab,
            actionTag = "home_open_creator_videos",
            modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp).padding(top = 4.dp)
          )
        }

        // Real Exported Videos or Honest Empty State
        if (recentVideos.isEmpty()) {
          item {
            HomeEmptyCard(
              icon = Icons.Default.VideoLibrary,
              title = "এখনো কোনো ভিডিও তৈরি হয়নি — এক্সপোর্ট করলে এখানে দেখাবে।",
              subtitle = "",
              actionLabel = "ভিডিও স্টুডিও খুলুন",
              onActionClick = onOpenCreatorTab,
              modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
          }
        } else {
          items(recentVideos, key = { it.uriString }) { video ->
            HomeExportedVideoCard(
              video = video,
              onShare = { onShareExportedVideo(video) },
              modifier = Modifier.fillMaxWidth().widthIn(max = 600.dp)
            )
          }
        }
      }

      // Shared Light Bottom Navigation
      AkibukiBottomNav(
        currentDestination = AppDestination.HOME,
        isDark = false,
        onSelectHome = {},
        onSelectDraw = onOpenDrawTab,
        onSelectCreator = onOpenCreatorTab,
        onOpenSettings = onOpenSettings
      )
    }
  }

  // Rename Draft Dialog
  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "ড্রাফটের নাম বদলান",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        OutlinedTextField(
          value = renameText,
          onValueChange = { renameText = it },
          singleLine = true,
          label = { Text("নতুন নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AkibukiColors.LightPrimary,
            focusedLabelColor = AkibukiColors.LightPrimary,
            cursorColor = AkibukiColors.LightPrimary
          ),
          modifier = Modifier.fillMaxWidth().testTag("home_rename_input")
        )
      },
      confirmButton = {
        Button(
          onClick = {
            val trimmed = renameText.trim()
            if (trimmed.isNotEmpty()) {
              onRenameDraft(target, trimmed)
            }
            renameTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
          shape = AkibukiRadii.Button
        ) {
          Text("সংরক্ষণ", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { renameTarget = null }) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 14.sp, color = AkibukiColors.LightSecondary)
        }
      }
    )
  }

  // Delete Draft Confirmation Dialog
  deleteTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      containerColor = AkibukiColors.LightSurface,
      shape = AkibukiRadii.Card,
      title = {
        Text(
          text = "ড্রাফট মুছে ফেলবেন?",
          fontFamily = HindSiliguri,
          fontSize = 17.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk
        )
      },
      text = {
        Text(
          text = "“${target.title}” স্থায়ীভাবে মুছে যাবে। এই কাজটি আর ফিরিয়ে আনা যাবে না।",
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          color = AkibukiColors.LightSecondary
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onDeleteDraft(target)
            deleteTarget = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.RecordRed),
          shape = AkibukiRadii.Button
        ) {
          Text("মুছে ফেলুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { deleteTarget = null },
          shape = AkibukiRadii.Button
        ) {
          Text("বাতিল", fontFamily = HindSiliguri, fontSize = 14.sp, color = AkibukiColors.LightInk)
        }
      }
    )
  }
}

@Composable
private fun HomeFormatCard(
  title: String,
  ratioLabel: String,
  frameWidthDp: Int,
  frameHeightDp: Int,
  tint: Color,
  tintBg: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    onClick = onClick,
    shape = AkibukiRadii.Card,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    shadowElevation = 1.dp,
    modifier = modifier
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(tintBg),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .width(frameWidthDp.dp)
            .height(frameHeightDp.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
            .border(2.dp, tint, RoundedCornerShape(6.dp)),
          contentAlignment = Alignment.Center
        ) {
          if (title == "YouTube" || title == "Reels") {
            Icon(
              imageVector = Icons.Default.PlayArrow,
              contentDescription = null,
              tint = tint,
              modifier = Modifier.size(14.dp)
            )
          } else {
            Icon(
              imageVector = Icons.Default.Brush,
              contentDescription = null,
              tint = tint,
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk,
        maxLines = 1
      )
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(tintBg)
          .padding(horizontal = 10.dp, vertical = 2.dp)
      ) {
        Text(
          text = ratioLabel,
          fontFamily = HindSiliguri,
          fontSize = 11.sp,
          fontWeight = FontWeight.SemiBold,
          color = tint
        )
      }
    }
  }
}

@Composable
private fun HomeSectionHeader(
  title: String,
  actionLabel: String?,
  onActionClick: () -> Unit,
  actionTag: String,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 17.sp,
        fontWeight = FontWeight.Bold,
        color = AkibukiColors.LightInk
      )
      Box(
        modifier = Modifier
          .width(34.dp)
          .height(3.dp)
          .clip(RoundedCornerShape(2.dp))
          .background(AkibukiColors.LightAmber)
      )
    }

    if (actionLabel != null) {
      TextButton(
        onClick = onActionClick,
        modifier = Modifier.testTag(actionTag)
      ) {
        Text(
          text = actionLabel,
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightPrimary
        )
        Icon(
          imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
          contentDescription = null,
          tint = AkibukiColors.LightPrimary,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}

@Composable
private fun HomeDraftCard(
  draft: DraftEntity,
  onOpen: () -> Unit,
  onRename: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onExport: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val thumbBitmap = remember(draft.thumbnailPath, draft.updatedAtMs) {
    val path = draft.thumbnailPath
    if (!path.isNullOrBlank()) {
      val file = File(path)
      if (file.exists()) {
        try {
          BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
        } catch (_: Exception) {
          null
        }
      } else null
    } else null
  }

  Surface(
    onClick = onOpen,
    shape = AkibukiRadii.Card,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    shadowElevation = 1.dp,
    modifier = modifier.testTag("home_draft_card_${draft.id}")
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1.32f)
          .background(AkibukiColors.LightSurfaceSoft),
        contentAlignment = Alignment.Center
      ) {
        if (thumbBitmap != null) {
          Image(
            bitmap = thumbBitmap,
            contentDescription = draft.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Icon(
            imageVector = Icons.Default.FolderOpen,
            contentDescription = draft.title,
            tint = AkibukiColors.LightSecondary,
            modifier = Modifier.size(28.dp)
          )
        }

        // Stroke count badge
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(AkibukiColors.LightInk.copy(alpha = 0.72f))
            .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
          Text(
            text = "${toBanglaDigits(draft.strokeCount)} স্ট্রোক",
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            color = Color.White
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = draft.title,
            fontFamily = HindSiliguri,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = AkibukiColors.LightInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = formatBanglaDateTime(draft.updatedAtMs),
            fontFamily = HindSiliguri,
            fontSize = 11.sp,
            color = AkibukiColors.LightSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("home_draft_menu_${draft.id}")
          ) {
            Icon(
              imageVector = Icons.Default.MoreVert,
              contentDescription = "আরও কাজ",
              tint = AkibukiColors.LightSecondary,
              modifier = Modifier.size(20.dp)
            )
          }
          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = AkibukiColors.LightSurface
          ) {
            DropdownMenuItem(
              text = { Text("খুলুন", fontFamily = HindSiliguri, color = AkibukiColors.LightInk) },
              leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null, tint = AkibukiColors.LightPrimary) },
              onClick = {
                menuExpanded = false
                onOpen()
              }
            )
            DropdownMenuItem(
              text = { Text("রপ্তানি করুন", fontFamily = HindSiliguri, color = AkibukiColors.LightPrimary, fontWeight = FontWeight.SemiBold) },
              leadingIcon = { Icon(Icons.Default.FileDownload, contentDescription = null, tint = AkibukiColors.LightPrimary) },
              onClick = {
                menuExpanded = false
                onExport()
              }
            )
            DropdownMenuItem(
              text = { Text("নাম বদলান", fontFamily = HindSiliguri, color = AkibukiColors.LightInk) },
              leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null, tint = AkibukiColors.LightInk) },
              onClick = {
                menuExpanded = false
                onRename()
              }
            )
            DropdownMenuItem(
              text = { Text("কপি করুন", fontFamily = HindSiliguri, color = AkibukiColors.LightInk) },
              leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null, tint = AkibukiColors.LightAmber) },
              onClick = {
                menuExpanded = false
                onDuplicate()
              }
            )
            DropdownMenuItem(
              text = { Text("মুছুন", fontFamily = HindSiliguri, color = AkibukiColors.RecordRed, fontWeight = FontWeight.Bold) },
              leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null, tint = AkibukiColors.RecordRed) },
              onClick = {
                menuExpanded = false
                onDelete()
              }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun HomeExportedVideoCard(
  video: ExportedVideoItem,
  onShare: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = AkibukiRadii.Card,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    shadowElevation = 1.dp,
    modifier = modifier
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier
          .width(72.dp)
          .height(52.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(AkibukiColors.LightPrimaryContainer),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Default.Movie,
          contentDescription = null,
          tint = AkibukiColors.LightPrimary,
          modifier = Modifier.size(26.dp)
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = video.title,
          fontFamily = HindSiliguri,
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        val meta = buildString {
          if (video.timestampMs > 0L) append(formatBanglaDateTime(video.timestampMs))
          if (video.resolutionLabel.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(video.resolutionLabel)
          }
          if (video.durationLabel.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append(video.durationLabel)
          }
        }
        Text(
          text = meta.ifBlank { "MP4 ভিডিও" },
          fontFamily = HindSiliguri,
          fontSize = 11.sp,
          color = AkibukiColors.LightSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Surface(
        onClick = onShare,
        shape = CircleShape,
        color = AkibukiColors.LightPrimaryContainer,
        modifier = Modifier.size(48.dp).testTag("home_share_video_btn")
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Default.Share,
            contentDescription = "ভিডিও শেয়ার করুন",
            tint = AkibukiColors.LightPrimary,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun HomeEmptyCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String,
  onActionClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = AkibukiRadii.Card,
    color = AkibukiColors.LightSurface,
    border = BorderStroke(1.dp, AkibukiColors.LightBorder),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 22.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(AkibukiColors.LightSurfaceSoft),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = AkibukiColors.LightPrimary,
          modifier = Modifier.size(24.dp)
        )
      }
      Text(
        text = title,
        fontFamily = HindSiliguri,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = AkibukiColors.LightInk,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
      )
      if (subtitle.isNotBlank()) {
        Text(
          text = subtitle,
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          color = AkibukiColors.LightSecondary,
          textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
      }
      Spacer(modifier = Modifier.height(2.dp))
      OutlinedButton(
        onClick = onActionClick,
        shape = AkibukiRadii.Button,
        border = BorderStroke(1.dp, AkibukiColors.LightPrimary)
      ) {
        Text(
          text = actionLabel,
          fontFamily = HindSiliguri,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          color = AkibukiColors.LightPrimary
        )
      }
    }
  }
}

private fun formatBanglaDateTime(timestampMs: Long): String {
  if (timestampMs <= 0L) return "এখন"
  val nowCal = Calendar.getInstance()
  val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
  val timeStr = toBanglaDigits(SimpleDateFormat("h:mm", Locale.US).format(Date(timestampMs)))
  val period = if (targetCal.get(Calendar.HOUR_OF_DAY) < 12) "সকাল" else if (targetCal.get(Calendar.HOUR_OF_DAY) < 17) "দুপুর" else if (targetCal.get(Calendar.HOUR_OF_DAY) < 20) "সন্ধ্যা" else "রাত"
  val isSameDay = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
    nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
  if (isSameDay) return "আজ, $period $timeStr"

  nowCal.add(Calendar.DAY_OF_YEAR, -1)
  val isYesterday = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR) &&
    nowCal.get(Calendar.DAY_OF_YEAR) == targetCal.get(Calendar.DAY_OF_YEAR)
  if (isYesterday) return "গতকাল, $period $timeStr"

  val months = arrayOf("জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে")
  val day = toBanglaDigits(targetCal.get(Calendar.DAY_OF_MONTH))
  val month = months[targetCal.get(Calendar.MONTH)]
  return "$day $month, $timeStr"
}
