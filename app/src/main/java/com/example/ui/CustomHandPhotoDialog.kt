package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.StudioPreferences
import com.example.model.CustomHandPhotoConfig
import com.example.ui.theme.AkibukiColors
import com.example.ui.theme.HindSiliguri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import kotlin.math.abs

/**
 * Settings dialog ("আমার হাতের ছবি") letting the user upload separate custom hand photos
 * for Chalk (blackboard) and Marker (whiteboard/notebook/parchment) using the zero-permission
 * Android Photo Picker (`PickVisualMedia`). Performs lightweight on-device corner-background
 * cleanup + crop, and provides drag UI for exact pen-tip anchor & size slider.
 */
@Composable
fun CustomHandPhotoDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cfg by remember { mutableStateOf(StudioPreferences.loadCustomHandPhotoConfig(context)) }
    var showHandEnabled by remember { mutableStateOf(StudioPreferences.loadBoardShowHand(context)) }
    var selectedSlotIsChalk by remember { mutableStateOf(true) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var isProcessing by remember { mutableStateOf(false) }
    var previewBoxSize by remember { mutableStateOf(IntSize.Zero) }

    val currentPath = if (selectedSlotIsChalk) cfg.chalkPhotoPath else cfg.markerPhotoPath
    val currentScale = if (selectedSlotIsChalk) cfg.chalkScale else cfg.markerScale
    val currentTipX = if (selectedSlotIsChalk) cfg.chalkTipX else cfg.markerTipX
    val currentTipY = if (selectedSlotIsChalk) cfg.chalkTipY else cfg.markerTipY

    val previewBitmap = remember(currentPath) {
        if (currentPath.isNullOrBlank()) null
        else try {
            val f = File(currentPath)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        } catch (_: Exception) {
            null
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        isProcessing = true
        statusText = "ছবির পটভূমি পরিষ্কার হচ্ছে..."
        val isChalkSlot = selectedSlotIsChalk
        scope.launch {
            val savedPath = withContext(Dispatchers.IO) {
                importAndCleanHandPhoto(context, uri, isChalkSlot)
            }
            isProcessing = false
            if (savedPath != null) {
                cfg = if (isChalkSlot) {
                    cfg.copy(chalkPhotoPath = savedPath)
                } else {
                    cfg.copy(markerPhotoPath = savedPath)
                }
                StudioPreferences.saveCustomHandPhotoConfig(context, cfg)
                statusText = "ছবি সংরক্ষিত! লাল বিন্দুটি টেনে কলম/চকের আগায় বসান।"
            } else {
                statusText = "ছবি পড়া যায়নি — আগের বিল্ট-ইন হাতই ব্যবহৃত হবে।"
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = AkibukiColors.LightBackground,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "আমার হাতের ছবি",
                            fontFamily = HindSiliguri,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = AkibukiColors.LightInk
                        )
                        Text(
                            text = "চক ও মার্কারের জন্য আলাদা হাতের ছবি (অফলাইন)",
                            fontFamily = HindSiliguri,
                            fontSize = 12.sp,
                            color = AkibukiColors.LightSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "বন্ধ করুন", tint = AkibukiColors.LightSecondary)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "বোর্ড ভিডিওতে হাত দেখান",
                        fontFamily = HindSiliguri,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = AkibukiColors.LightInk
                    )
                    Switch(
                        checked = showHandEnabled,
                        onCheckedChange = {
                            showHandEnabled = it
                            StudioPreferences.saveBoardShowHand(context, it)
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = AkibukiColors.LightPrimary),
                        modifier = Modifier.testTag("custom_hand_enable_switch")
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Separate slots for Chalk vs Marker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { selectedSlotIsChalk = true },
                        shape = RoundedCornerShape(12.dp),
                        color = if (selectedSlotIsChalk) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hand_slot_chalk")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "চকের হাত",
                                fontFamily = HindSiliguri,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (selectedSlotIsChalk) Color.White else AkibukiColors.LightInk
                            )
                        }
                    }
                    Surface(
                        onClick = { selectedSlotIsChalk = false },
                        shape = RoundedCornerShape(12.dp),
                        color = if (!selectedSlotIsChalk) AkibukiColors.LightPrimary else AkibukiColors.LightSurfaceSoft,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("hand_slot_marker")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "মার্কারের হাত",
                                fontFamily = HindSiliguri,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (!selectedSlotIsChalk) Color.White else AkibukiColors.LightInk
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Interactive anchor drag box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selectedSlotIsChalk) Color(0xFF163A2B) else Color(0xFFF3F6F9))
                        .onSizeChanged { previewBoxSize = it }
                        .pointerInput(selectedSlotIsChalk, cfg) {
                            detectDragGestures { change, _ ->
                                change.consume()
                                if (previewBoxSize.width > 0 && previewBoxSize.height > 0) {
                                    val nx = (change.position.x / previewBoxSize.width).coerceIn(0f, 1f)
                                    val ny = (change.position.y / previewBoxSize.height).coerceIn(0f, 1f)
                                    cfg = if (selectedSlotIsChalk) {
                                        cfg.copy(chalkTipX = nx, chalkTipY = ny)
                                    } else {
                                        cfg.copy(markerTipX = nx, markerTipY = ny)
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap.asImageBitmap(),
                            contentDescription = "নির্বাচিত হাতের ছবি",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(12.dp)
                        )
                        // Red draggable tip anchor indicator
                        if (previewBoxSize.width > 0 && previewBoxSize.height > 0) {
                            val axDp = with(androidx.compose.ui.platform.LocalDensity.current) {
                                (currentTipX * previewBoxSize.width).toDp()
                            }
                            val ayDp = with(androidx.compose.ui.platform.LocalDensity.current) {
                                (currentTipY * previewBoxSize.height).toDp()
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = (axDp - 10.dp).coerceAtLeast(0.dp), top = (ayDp - 10.dp).coerceAtLeast(0.dp))
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xDDDC2626))
                            )
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = if (selectedSlotIsChalk) Color.White.copy(0.75f) else AkibukiColors.LightSecondary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "বিল্ট-ইন হাত চালু আছে",
                                fontFamily = HindSiliguri,
                                fontSize = 13.sp,
                                color = if (selectedSlotIsChalk) Color.White else AkibukiColors.LightInk
                            )
                            Text(
                                text = "সাদা বা একরঙা পটভূমিতে হাতের ছবি বাছুন",
                                fontFamily = HindSiliguri,
                                fontSize = 11.sp,
                                color = if (selectedSlotIsChalk) Color.White.copy(0.75f) else AkibukiColors.LightSecondary
                            )
                        }
                    }
                }

                statusText?.let { msg ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = msg,
                        fontFamily = HindSiliguri,
                        fontSize = 11.sp,
                        color = AkibukiColors.LightPrimary
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = "হাতের আকার",
                    fontFamily = HindSiliguri,
                    fontSize = 12.sp,
                    color = AkibukiColors.LightSecondary
                )
                Slider(
                    value = currentScale,
                    onValueChange = { v ->
                        cfg = if (selectedSlotIsChalk) cfg.copy(chalkScale = v) else cfg.copy(markerScale = v)
                    },
                    valueRange = 0.55f..1.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = AkibukiColors.LightPrimary,
                        activeTrackColor = AkibukiColors.LightPrimary
                    )
                )

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            cfg = if (selectedSlotIsChalk) {
                                cfg.copy(chalkPhotoPath = null, chalkScale = 1.0f, chalkTipX = 0.16f, chalkTipY = 0.14f)
                            } else {
                                cfg.copy(markerPhotoPath = null, markerScale = 1.0f, markerTipX = 0.14f, markerTipY = 0.12f)
                            }
                            StudioPreferences.saveCustomHandPhotoConfig(context, cfg)
                            statusText = "বিল্ট-ইন হাতে ফিরে যাওয়া হয়েছে।"
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AkibukiColors.LightBorder),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("রিসেট", fontFamily = HindSiliguri, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !isProcessing,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AkibukiColors.LightPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("custom_hand_pick_btn")
                    ) {
                        Text(
                            text = if (isProcessing) "প্রস্তুত হচ্ছে..." else "ছবি বাছুন",
                            fontFamily = HindSiliguri,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                Button(
                    onClick = {
                        StudioPreferences.saveCustomHandPhotoConfig(context, cfg)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AkibukiColors.LightInk,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("custom_hand_save_btn")
                ) {
                    Text("সম্পন্ন", fontFamily = HindSiliguri, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

/**
 * Safely decodes a user-selected hand photo via ContentResolver, downscales to max 640px,
 * runs lightweight border flood-fill background removal (uniform white/light/solid borders),
 * crops tightly around opaque pixels, and saves as transparent PNG inside app filesDir.
 */
private fun importAndCleanHandPhoto(context: Context, uri: Uri, isChalk: Boolean): String? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxDim / sample > 640) sample *= 2

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val cleaned = removeBorderBackgroundAndCrop(raw)
        if (cleaned != raw) {
            try { raw.recycle() } catch (_: Exception) {}
        }

        val dir = File(context.filesDir, "custom_hands").apply { mkdirs() }
        val outFile = File(dir, if (isChalk) "hand_chalk.png" else "hand_marker.png")
        FileOutputStream(outFile).use { fos ->
            cleaned.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        outFile.absolutePath
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Exception) {
        null
    }
}

/**
 * Lightweight border flood-fill removing background pixels visually close to the 4 corner colors.
 * Falls back cleanly to the uncropped image if anything unexpected occurs.
 */
fun removeBorderBackgroundAndCrop(src: Bitmap, colorTolerance: Int = 52): Bitmap {
    return try {
        val w = src.width
        val h = src.height
        if (w < 4 || h < 4) return src
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val bgRef = pixels[0]
        val br = AndroidColor.red(bgRef)
        val bg = AndroidColor.green(bgRef)
        val bb = AndroidColor.blue(bgRef)

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>()

        fun pushIfBg(idx: Int) {
            if (idx < 0 || idx >= pixels.size || visited[idx]) return
            val c = pixels[idx]
            val dist = abs(AndroidColor.red(c) - br) + abs(AndroidColor.green(c) - bg) + abs(AndroidColor.blue(c) - bb)
            if (dist <= colorTolerance * 3) {
                visited[idx] = true
                queue.add(idx)
            }
        }

        for (x in 0 until w) {
            pushIfBg(x)
            pushIfBg((h - 1) * w + x)
        }
        for (y in 0 until h) {
            pushIfBg(y * w)
            pushIfBg(y * w + (w - 1))
        }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            pixels[idx] = AndroidColor.TRANSPARENT
            val x = idx % w
            val y = idx / w
            if (x > 0) pushIfBg(idx - 1)
            if (x < w - 1) pushIfBg(idx + 1)
            if (y > 0) pushIfBg(idx - w)
            if (y < h - 1) pushIfBg(idx + w)
        }

        // Compute tight bounding box of remaining opaque pixels
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val rowOff = y * w
            for (x in 0 until w) {
                if (AndroidColor.alpha(pixels[rowOff + x]) > 24) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        val out = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
        if (maxX > minX + 10 && maxY > minY + 10) {
            val cropped = Bitmap.createBitmap(out, minX, minY, maxX - minX + 1, maxY - minY + 1)
            if (cropped != out) out.recycle()
            cropped
        } else {
            out
        }
    } catch (_: Exception) {
        src
    }
}
