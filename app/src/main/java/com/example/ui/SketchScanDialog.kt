package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RestartAlt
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.model.ScanCleanupParams
import com.example.model.ScanImportRole
import com.example.model.ScanOutputMode
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.AkibukiRadii
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class ScanStep { PICK_SOURCE, CROP_CORNERS, CLEANUP }

/**
 * Full-screen 100% offline sketch scanner dialog:
 * - Source: Camera (FileProvider + graceful runtime CAMERA permission denial) or Photo Picker (zero broad permissions)
 * - Step 1: Auto-detected 4-corner quad with manual dragging
 * - Step 2: Perspective warp + shadow removal + paper whitening + line darkness + Line-Art (transparent) vs Photo mode
 * - Press-and-hold preview to compare original vs cleaned
 * - Choose import role: আঁকার লেয়ার or ট্রেসিং রেফারেন্স
 */
@Composable
fun SketchScanDialog(
  maxCanvasDimPx: Int,
  onImportScannedLayer: (bitmap: Bitmap, layerName: String, role: ScanImportRole) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var step by remember { mutableStateOf(ScanStep.PICK_SOURCE) }
  var rawBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var cornersNorm by remember {
    mutableStateOf(
      listOf(Offset(0.06f, 0.06f), Offset(0.94f, 0.06f), Offset(0.94f, 0.94f), Offset(0.06f, 0.94f))
    )
  }
  var activeCornerIdx by remember { mutableIntStateOf(-1) }
  var cropStageSize by remember { mutableStateOf(IntSize(1, 1)) }

  var warpedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var cleanedBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var cleanupParams by remember { mutableStateOf(ScanCleanupParams()) }
  var importRole by remember { mutableStateOf(ScanImportRole.ARTWORK_LAYER) }
  var layerName by remember { mutableStateOf("স্ক্যান") }
  var holdShowOriginal by remember { mutableStateOf(false) }

  var isBusy by remember { mutableStateOf(false) }
  var busyLabel by remember { mutableStateOf("") }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

  fun loadPickedUri(uri: Uri) {
    errorMessage = null
    isBusy = true
    busyLabel = "ছবি পড়া হচ্ছে ও কাগজের কোণা খোঁজা হচ্ছে..."
    scope.launch {
      val maxDim = maxCanvasDimPx.coerceIn(800, 1800)
      val loaded = withContext(Dispatchers.IO) {
        SketchScanEngine.loadDownsampledBitmap(context, uri, maxDim = maxDim)
      }
      if (loaded == null) {
        isBusy = false
        errorMessage = "ছবিটি পড়া যায়নি। অনুগ্রহ করে অন্য একটি ছবি বাছাই করুন।"
        return@launch
      }
      val detected = withContext(Dispatchers.Default) {
        SketchScanEngine.detectPaperCornersNormalized(loaded)
      }
      rawBitmap = loaded
      cornersNorm = detected
      isBusy = false
      step = ScanStep.CROP_CORNERS
    }
  }

  val galleryLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) loadPickedUri(uri)
  }

  val cameraLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
  ) { success ->
    val uri = pendingCameraUri
    if (success && uri != null) {
      loadPickedUri(uri)
    } else if (!success) {
      errorMessage = "ছবি তোলা বাতিল করা হয়েছে।"
    }
  }

  fun launchCameraCapture() {
    try {
      val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
      val tempFile = File(scanDir, "scan_${System.currentTimeMillis()}.jpg")
      val authority = "${context.packageName}.fileprovider"
      val uri = FileProvider.getUriForFile(context, authority, tempFile)
      pendingCameraUri = uri
      errorMessage = null
      cameraLauncher.launch(uri)
    } catch (_: Exception) {
      errorMessage = "ক্যামেরা চালু করা যায়নি। গ্যালারি থেকে ছবি বাছাই করতে পারেন।"
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      launchCameraCapture()
    } else {
      errorMessage = "ক্যামেরা অনুমতি দেওয়া হয়নি। গ্যালারি থেকে ছবি বেছে নিন অথবা সেটিংস থেকে অনুমতি দিন।"
    }
  }

  // Re-run cleanup preview off main thread whenever slider/mode changes
  LaunchedEffect(step, warpedBitmap, cleanupParams) {
    val src = warpedBitmap ?: return@LaunchedEffect
    if (step != ScanStep.CLEANUP) return@LaunchedEffect
    isBusy = true
    busyLabel = "কাগজ পরিষ্কার হচ্ছে..."
    delay(60)
    val result = withContext(Dispatchers.Default) {
      SketchScanEngine.cleanupSketchBitmap(src, cleanupParams)
    }
    cleanedBitmap = result
    isBusy = false
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(AkibukiColors.LightBackground)
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Top header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(AkibukiRadii.Chip)
              .background(AkibukiColors.LightPrimaryContainer),
            contentAlignment = Alignment.Center
          ) {
            Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = AkibukiColors.LightPrimary)
          }
          Column {
            Text(
              text = "কাগজ স্ক্যান করুন",
              fontFamily = HindSiliguri,
              fontSize = 18.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk
            )
            Text(
              text = when (step) {
                ScanStep.PICK_SOURCE -> "অফলাইন — ছবি তুলুন বা গ্যালারি থেকে নিন"
                ScanStep.CROP_CORNERS -> "ধাপ ১/২: কাগজের ৪ কোণা ঠিক করুন"
                ScanStep.CLEANUP -> "ধাপ ২/২: পরিষ্কার করে লেয়ারে নিন"
              },
              fontFamily = HindSiliguri,
              fontSize = 12.sp,
              color = AkibukiColors.LightSecondary
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Default.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
        }
      }

      errorMessage?.let { msg ->
        Surface(
          color = AkibukiColors.RecordRedContainer,
          shape = AkibukiRadii.Chip,
          border = BorderStroke(1.dp, AkibukiColors.RecordRed.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Text(
            text = msg,
            fontFamily = HindSiliguri,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = AkibukiColors.RecordRed,
            modifier = Modifier.padding(10.dp)
          )
        }
      }

      when (step) {
        ScanStep.PICK_SOURCE -> {
          Column(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Box(
              modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(AkibukiColors.LightPrimaryContainer),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                Icons.Default.DocumentScanner,
                contentDescription = null,
                tint = AkibukiColors.LightPrimary,
                modifier = Modifier.size(42.dp)
              )
            }
            Spacer(Modifier.height(14.dp))
            Text(
              text = "খাতার আঁকা বা ক্যালিগ্রাফি স্ক্যান করুন",
              fontFamily = HindSiliguri,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = AkibukiColors.LightInk,
              textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
              text = "কাগজের ছায়া ও দাগ সরিয়ে স্বচ্ছ লাইন আর্ট বানিয়ে সরাসরি ক্যানভাসে লেয়ার হিসেবে যুক্ত হবে। কোনো ইন্টারনেট লাগে না।",
              fontFamily = HindSiliguri,
              fontSize = 13.sp,
              color = AkibukiColors.LightSecondary,
              textAlign = TextAlign.Center,
              modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(22.dp))
            Button(
              onClick = {
                val hasPerm = ContextCompat.checkSelfPermission(
                  context,
                  Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) launchCameraCapture()
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
              },
              shape = AkibukiRadii.Button,
              colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
              modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("scan_camera_btn")
            ) {
              Icon(Icons.Default.CameraAlt, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text("ক্যামেরা দিয়ে ছবি তুলুন", fontFamily = HindSiliguri, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
              onClick = {
                galleryLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              shape = AkibukiRadii.Button,
              border = BorderStroke(1.5.dp, AkibukiColors.LightPrimary),
              modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("scan_gallery_btn")
            ) {
              Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AkibukiColors.LightPrimary)
              Spacer(Modifier.width(8.dp))
              Text("গ্যালারি থেকে ছবি বাছুন", fontFamily = HindSiliguri, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
            }
          }
        }

        ScanStep.CROP_CORNERS -> {
          val src = rawBitmap
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .clip(AkibukiRadii.Card)
              .background(Color(0xFF1A1E1C))
              .onSizeChanged { cropStageSize = it },
            contentAlignment = Alignment.Center
          ) {
            if (src != null && !src.isRecycled) {
              val availW = cropStageSize.width.toFloat().coerceAtLeast(1f)
              val availH = cropStageSize.height.toFloat().coerceAtLeast(1f)
              val fitScale = minOf(availW / src.width.toFloat(), availH / src.height.toFloat())
              val drawW = src.width * fitScale
              val drawH = src.height * fitScale
              val originX = (availW - drawW) / 2f
              val originY = (availH - drawH) / 2f

              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .pointerInput(drawW, drawH, originX, originY) {
                    detectDragGestures(
                      onDragStart = { pos ->
                        val tol = 72f
                        var found = -1
                        var bestD = tol
                        cornersNorm.forEachIndexed { idx, cn ->
                          val cx = originX + cn.x * drawW
                          val cy = originY + cn.y * drawH
                          val d = hypot(pos.x - cx, pos.y - cy)
                          if (d < bestD) { bestD = d; found = idx }
                        }
                        activeCornerIdx = found
                      },
                      onDragEnd = { activeCornerIdx = -1 },
                      onDragCancel = { activeCornerIdx = -1 },
                      onDrag = { change, _ ->
                        val idx = activeCornerIdx
                        if (idx in 0..3) {
                          change.consume()
                          val nx = ((change.position.x - originX) / drawW.coerceAtLeast(1f)).coerceIn(0.01f, 0.99f)
                          val ny = ((change.position.y - originY) / drawH.coerceAtLeast(1f)).coerceIn(0.01f, 0.99f)
                          val copy = cornersNorm.toMutableList()
                          copy[idx] = Offset(nx, ny)
                          cornersNorm = copy
                        }
                      }
                    )
                  }
              ) {
                Image(
                  bitmap = src.asImageBitmap(),
                  contentDescription = "স্ক্যান ছবি",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize()
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val pts = cornersNorm.map { Offset(originX + it.x * drawW, originY + it.y * drawH) }
                  if (pts.size == 4) {
                    val path = Path().apply {
                      moveTo(pts[0].x, pts[0].y)
                      lineTo(pts[1].x, pts[1].y)
                      lineTo(pts[2].x, pts[2].y)
                      lineTo(pts[3].x, pts[3].y)
                      close()
                    }
                    drawPath(path, Color(0xFF2FA37C).copy(alpha = 0.16f))
                    drawPath(path, Color(0xFF2FA37C), style = Stroke(width = 4f))
                    pts.forEachIndexed { idx, p ->
                      val isAct = idx == activeCornerIdx
                      drawCircle(Color.White, radius = if (isAct) 22f else 18f, center = p)
                      drawCircle(AkibukiColors.LightPrimary, radius = if (isAct) 15f else 12f, center = p)
                    }
                  }
                }
              }
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                val bmp = rawBitmap ?: return@OutlinedButton
                scope.launch {
                  cornersNorm = withContext(Dispatchers.Default) {
                    SketchScanEngine.detectPaperCornersNormalized(bmp)
                  }
                }
              },
              shape = AkibukiRadii.Button,
              modifier = Modifier.heightIn(min = 48.dp)
            ) {
              Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("আবার খুঁজুন", fontFamily = HindSiliguri, fontSize = 12.sp)
            }
            Button(
              onClick = {
                val bmp = rawBitmap ?: return@Button
                isBusy = true
                busyLabel = "সোজা করা হচ্ছে ও পরিষ্কার হচ্ছে..."
                scope.launch {
                  val maxDim = maxCanvasDimPx.coerceIn(800, 1600)
                  val warped = withContext(Dispatchers.Default) {
                    SketchScanEngine.perspectiveWarpQuad(bmp, cornersNorm, maxOutDim = maxDim)
                  }
                  warpedBitmap = warped
                  isBusy = false
                  step = ScanStep.CLEANUP
                }
              },
              shape = AkibukiRadii.Button,
              colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scan_straighten_btn")
            ) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("সোজা করুন ও এগোন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
          }
        }

        ScanStep.CLEANUP -> {
          // Hold-to-compare live preview
          Surface(
            color = Color(0xFFEDE8DF),
            shape = AkibukiRadii.Card,
            border = BorderStroke(1.dp, AkibukiColors.LightBorder),
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .pointerInput(Unit) {
                detectTapGestures(
                  onPress = {
                    holdShowOriginal = true
                    tryAwaitRelease()
                    holdShowOriginal = false
                  }
                )
              }
          ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
              val showBmp = if (holdShowOriginal) warpedBitmap else (cleanedBitmap ?: warpedBitmap)
              if (showBmp != null && !showBmp.isRecycled) {
                Image(
                  bitmap = showBmp.asImageBitmap(),
                  contentDescription = if (holdShowOriginal) "মূল ছবি" else "পরিষ্কার স্ক্যান",
                  contentScale = ContentScale.Fit,
                  modifier = Modifier.fillMaxSize().padding(8.dp)
                )
              }
              Box(
                modifier = Modifier
                  .align(Alignment.TopStart)
                  .padding(8.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(Color.Black.copy(alpha = 0.65f))
                  .padding(horizontal = 10.dp, vertical = 4.dp)
              ) {
                Text(
                  text = if (holdShowOriginal) "মূল ছবি" else "চেপে ধরে মূল ছবি দেখুন",
                  fontFamily = HindSiliguri,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = Color.White
                )
              }
            }
          }

          // Scrollable controls
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 260.dp)
              .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            // Mode chips: লাইন আর্ট / ছবি হিসেবে
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ScanOutputMode.entries.forEach { mode ->
                val active = cleanupParams.mode == mode
                Surface(
                  onClick = { cleanupParams = cleanupParams.copy(mode = mode) },
                  shape = AkibukiRadii.Chip,
                  color = if (active) AkibukiColors.LightPrimary else AkibukiColors.LightSurface,
                  border = BorderStroke(1.dp, if (active) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text(
                      mode.labelBn,
                      fontFamily = HindSiliguri,
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (active) Color.White else AkibukiColors.LightInk
                    )
                  }
                }
              }
            }

            // Cleanup sliders
            ScanSlider("কাগজ সাদা করুন", cleanupParams.whiteBalance) {
              cleanupParams = cleanupParams.copy(whiteBalance = it)
            }
            ScanSlider("দাগ ও ছায়া কমান", cleanupParams.shadowRemoval) {
              cleanupParams = cleanupParams.copy(shadowRemoval = it)
            }
            ScanSlider("লাইন গাঢ় করুন", cleanupParams.lineDarkness) {
              cleanupParams = cleanupParams.copy(lineDarkness = it)
            }

            // Layer Name input
            OutlinedTextField(
              value = layerName,
              onValueChange = { layerName = it },
              label = { Text("লেয়ারের নাম", fontFamily = HindSiliguri, fontSize = 12.sp) },
              singleLine = true,
              shape = AkibukiRadii.Chip,
              modifier = Modifier.fillMaxWidth()
            )

            // Import Role choice: আঁকার লেয়ার / ট্রেসিং রেফারেন্স
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              ScanImportRole.entries.forEach { role ->
                val active = importRole == role
                Surface(
                  onClick = { importRole = role },
                  shape = AkibukiRadii.Chip,
                  color = if (active) AkibukiColors.LightPrimaryContainer else AkibukiColors.LightSurface,
                  border = BorderStroke(if (active) 2.dp else 1.dp, if (active) AkibukiColors.LightPrimary else AkibukiColors.LightBorder),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                  Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                      role.labelBn,
                      fontFamily = HindSiliguri,
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (active) AkibukiColors.LightPrimary else AkibukiColors.LightInk
                    )
                  }
                }
              }
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { step = ScanStep.CROP_CORNERS },
              shape = AkibukiRadii.Button,
              modifier = Modifier.heightIn(min = 48.dp)
            ) {
              Text("কোণা বদলান", fontFamily = HindSiliguri, fontSize = 12.sp, color = AkibukiColors.LightSecondary)
            }
            Button(
              onClick = {
                val finalBmp = cleanedBitmap ?: warpedBitmap
                if (finalBmp != null && !finalBmp.isRecycled) {
                  val safeCopy = finalBmp.copy(Bitmap.Config.ARGB_8888, false)
                  onImportScannedLayer(safeCopy, layerName.trim().ifBlank { "স্ক্যান" }, importRole)
                  onDismiss()
                } else {
                  errorMessage = "স্ক্যান করা ছবিটি পাওয়া যায়নি।"
                }
              },
              enabled = !isBusy && (cleanedBitmap != null || warpedBitmap != null),
              shape = AkibukiRadii.Button,
              colors = ButtonDefaults.buttonColors(containerColor = AkibukiColors.LightPrimary),
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scan_import_btn")
            ) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("লেয়ারে যোগ করুন", fontFamily = HindSiliguri, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      if (isBusy) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(AkibukiRadii.Chip)
            .background(AkibukiColors.LightPrimaryContainer)
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp, color = AkibukiColors.LightPrimary)
          Text(busyLabel, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightPrimary)
        }
      }
    }
  }
}

@Composable
private fun ScanSlider(label: String, value: Float, onChange: (Float) -> Unit) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(AkibukiRadii.Chip)
      .background(AkibukiColors.LightSurface)
      .border(1.dp, AkibukiColors.LightBorder, AkibukiRadii.Chip)
      .padding(horizontal = 12.dp, vertical = 4.dp)
  ) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AkibukiColors.LightInk)
      Text("${toBanglaDigits((value * 100).roundToInt())}%", fontFamily = HindSiliguri, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AkibukiColors.LightPrimary)
    }
    Slider(
      value = value.coerceIn(0f, 1f),
      onValueChange = onChange,
      valueRange = 0f..1f,
      colors = SliderDefaults.colors(
        thumbColor = AkibukiColors.LightPrimary,
        activeTrackColor = AkibukiColors.LightPrimary,
        inactiveTrackColor = AkibukiColors.LightSurfaceSoft
      )
    )
  }
}
