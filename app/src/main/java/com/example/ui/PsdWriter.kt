package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.example.model.Layer
import com.example.model.LayerBlendMode
import com.example.model.LayerType
import com.example.model.PaperTextureType
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt

/**
 * Standards-compliant Adobe Photoshop PSD (v1, RGB 8-bit, RGBA) binary writer & inspector.
 *
 * Opens natively in Adobe Photoshop, Krita, GIMP, and Photopea with:
 * - Individual layers (names preserved in Unicode `luni` blocks for Bangla support)
 * - Layer groups via Photoshop `lsct` section divider markers (open/closed + closing marker)
 * - Visibility flags, opacity (0..255), blend mode mapping (`norm`, `mul `, `scrn`, `over`, `dark`, `lite`)
 * - Full per-layer transparency via PackBits RLE-compressed planar RGBA channels
 * - Merged composite image matching canvas exactly
 */
object PsdWriter {

  data class PsdExportResult(
    val width: Int,
    val height: Int,
    val exportedLayerCount: Int,
    val exportedGroupCount: Int,
    val fallbackBlendCount: Int
  )

  private data class PsdLayerRecord(
    val name: String,
    val top: Int,
    val left: Int,
    val bottom: Int,
    val right: Int,
    val blendKey: String,
    val opacityByte: Int,
    val visible: Boolean,
    val isSectionDivider: Boolean = false,
    val dividerType: Int = 0, // 0=normal, 1=open folder, 2=closed folder, 3=bounding </Layer group>
    val channels: List<Pair<Short, ByteArray>> // (channelId: -1 A, 0 R, 1 G, 2 B) -> compressed channel bytes
  )

  fun mapBlendModeToPsdKey(mode: LayerBlendMode): Pair<String, Boolean> {
    return when (mode) {
      LayerBlendMode.NORMAL -> "norm" to false
      LayerBlendMode.MULTIPLY -> "mul " to false
      LayerBlendMode.SCREEN -> "scrn" to false
      LayerBlendMode.OVERLAY -> "over" to false
      LayerBlendMode.DARKEN -> "dark" to false
      LayerBlendMode.LIGHTEN -> "lite" to false
    }
  }

  /**
   * Exports [layers] into [outputStream] as a compliant layered PSD file.
   */
  fun writeLayeredPsd(
    context: Context?,
    layers: List<Layer>,
    paperWidth: Int,
    paperHeight: Int,
    canvasColor: Color? = null,
    canvasBgImage: ImageBitmap? = null,
    outputStream: OutputStream
  ): PsdExportResult {
    val w = paperWidth.coerceAtLeast(1)
    val h = paperHeight.coerceAtLeast(1)
    val bgLayer = layers.find { it.type == LayerType.BACKGROUND }
    val paperTexture = bgLayer?.paperTexture ?: PaperTextureType.COLD_PRESS
    val bgColorArgb = (canvasColor ?: bgLayer?.backgroundColor ?: Color.White).toArgbCompat()

    val records = mutableListOf<PsdLayerRecord>()
    var groupCount = 0
    var contentLayerCount = 0
    var fallbackBlends = 0

    // 1. Background layer at bottom (if present)
    val bgBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val bgCanvas = Canvas(bgBmp)
    bgCanvas.drawColor(bgColorArgb)
    val resolvedBgImg = canvasBgImage ?: bgLayer?.backgroundImageBitmap
    if (resolvedBgImg != null) {
      bgCanvas.drawBitmap(
        resolvedBgImg.toAndroidBitmapSafe(),
        null,
        android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat()),
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      )
    }
    GalleryExporter.renderPaperTextureToCanvas(bgCanvas, w, h, paperTexture)
    records.add(
      buildBitmapRecord(
        name = bgLayer?.name?.ifBlank { "ব্যাকগ্রাউন্ড" } ?: "ব্যাকগ্রাউন্ড",
        bitmap = bgBmp,
        blendMode = LayerBlendMode.NORMAL,
        opacity = bgLayer?.opacity ?: 1f,
        visible = bgLayer?.visible ?: true
      )
    )
    bgBmp.recycle()

    // 2. Render units bottom-to-top, wrapping groups with lsct=3 bottom divider and lsct=1/2 top header
    val units = LayerGroupOps.buildBottomToTopRenderUnits(layers, includeHidden = true)
    for (unit in units) {
      when (unit) {
        is LayerGroupOps.RenderUnit.Single -> {
          val layer = unit.layer
          if (!CanvasExportRenderer.shouldExportLayer(layer)) continue
          val bmp = CanvasExportRenderer.renderSingleLayerBitmap(
            context = context,
            layer = layer,
            paperWidth = w,
            paperHeight = h,
            outWidth = w,
            outHeight = h,
            paperTexture = paperTexture,
            bgColorArgb = bgColorArgb
          ) ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888) // keep hidden/empty layer record intact
          val (key, fellBack) = mapBlendModeToPsdKey(layer.blendMode)
          if (fellBack) fallbackBlends++
          records.add(
            buildBitmapRecord(
              name = layer.name,
              bitmap = bmp,
              blendMode = layer.blendMode,
              opacity = layer.opacity,
              visible = layer.visible,
              explicitBlendKey = key
            )
          )
          bmp.recycle()
          contentLayerCount++
        }
        is LayerGroupOps.RenderUnit.Group -> {
          val grp = unit.group
          val exportableKids = unit.childrenBottomToTop.filter { CanvasExportRenderer.shouldExportLayer(it) }
          if (exportableKids.isEmpty()) continue
          groupCount++

          // Photoshop stores closing divider at BOTTOM of the group (before its children in bottom-to-top order)
          records.add(buildDividerRecord(name = "</Layer group>", dividerType = 3, visible = true, opacity = 255, blendKey = "norm"))

          for (child in exportableKids) {
            val childBmp = CanvasExportRenderer.renderSingleLayerBitmap(
              context = context,
              layer = child,
              paperWidth = w,
              paperHeight = h,
              outWidth = w,
              outHeight = h,
              paperTexture = paperTexture,
              bgColorArgb = bgColorArgb
            ) ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            val (cKey, cFellBack) = mapBlendModeToPsdKey(child.blendMode)
            if (cFellBack) fallbackBlends++
            records.add(
              buildBitmapRecord(
                name = child.name,
                bitmap = childBmp,
                blendMode = child.blendMode,
                opacity = child.opacity,
                visible = child.visible,
                explicitBlendKey = cKey
              )
            )
            childBmp.recycle()
            contentLayerCount++
          }

          val (gKey, gFellBack) = mapBlendModeToPsdKey(grp.blendMode)
          if (gFellBack) fallbackBlends++
          records.add(
            buildDividerRecord(
              name = grp.name,
              dividerType = if (grp.isGroupExpanded) 1 else 2,
              visible = grp.visible,
              opacity = (grp.opacity * 255f).roundToInt().coerceIn(0, 255),
              blendKey = gKey
            )
          )
        }
      }
    }

    // 3. Render merged composite matching canvas exactly (respecting groups, blends, adjustments, exclusions)
    val compositeBmp = CanvasExportRenderer.renderComposite(
      context = context,
      layers = layers,
      paperWidth = w,
      paperHeight = h,
      canvasColor = canvasColor,
      canvasBgImage = canvasBgImage,
      includeBackground = true
    )

    writePsdBinary(w, h, records, compositeBmp, outputStream)
    compositeBmp.recycle()

    return PsdExportResult(
      width = w,
      height = h,
      exportedLayerCount = contentLayerCount,
      exportedGroupCount = groupCount,
      fallbackBlendCount = fallbackBlends
    )
  }

  private fun androidx.compose.ui.graphics.Color.toArgbCompat(): Int {
    return AndroidColor.argb(
      (alpha * 255f).roundToInt().coerceIn(0, 255),
      (red * 255f).roundToInt().coerceIn(0, 255),
      (green * 255f).roundToInt().coerceIn(0, 255),
      (blue * 255f).roundToInt().coerceIn(0, 255)
    )
  }

  private fun ImageBitmap.toAndroidBitmapSafe(): Bitmap {
    val arr = IntArray(width * height)
    readPixels(arr)
    val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    out.setPixels(arr, 0, width, 0, 0, width, height)
    return out
  }

  private fun buildDividerRecord(
    name: String,
    dividerType: Int,
    visible: Boolean,
    opacity: Int,
    blendKey: String
  ): PsdLayerRecord {
    val emptyCh = encodePackBitsChannel(ByteArray(0), 0, 0)
    val channels = listOf(
      (-1).toShort() to emptyCh,
      0.toShort() to emptyCh,
      1.toShort() to emptyCh,
      2.toShort() to emptyCh
    )
    return PsdLayerRecord(
      name = name,
      top = 0,
      left = 0,
      bottom = 0,
      right = 0,
      blendKey = blendKey,
      opacityByte = opacity.coerceIn(0, 255),
      visible = visible,
      isSectionDivider = true,
      dividerType = dividerType,
      channels = channels
    )
  }

  private fun buildBitmapRecord(
    name: String,
    bitmap: Bitmap,
    blendMode: LayerBlendMode,
    opacity: Float,
    visible: Boolean,
    explicitBlendKey: String = mapBlendModeToPsdKey(blendMode).first
  ): PsdLayerRecord {
    val bw = bitmap.width
    val bh = bitmap.height
    val pixels = IntArray(bw * bh)
    bitmap.getPixels(pixels, 0, bw, 0, 0, bw, bh)

    // Crop to tight non-transparent bounding box for smaller PSD files
    var minX = bw
    var minY = bh
    var maxX = -1
    var maxY = -1
    for (y in 0 until bh) {
      val off = y * bw
      for (x in 0 until bw) {
        if (((pixels[off + x] ushr 24) and 0xFF) != 0) {
          if (x < minX) minX = x
          if (x > maxX) maxX = x
          if (y < minY) minY = y
          if (y > maxY) maxY = y
        }
      }
    }

    if (maxX < minX || maxY < minY) {
      val emptyCh = encodePackBitsChannel(ByteArray(0), 0, 0)
      return PsdLayerRecord(
        name = name,
        top = 0, left = 0, bottom = 0, right = 0,
        blendKey = explicitBlendKey,
        opacityByte = (opacity * 255f).roundToInt().coerceIn(0, 255),
        visible = visible,
        channels = listOf(
          (-1).toShort() to emptyCh,
          0.toShort() to emptyCh,
          1.toShort() to emptyCh,
          2.toShort() to emptyCh
        )
      )
    }

    val rw = maxX - minX + 1
    val rh = maxY - minY + 1
    val aPlane = ByteArray(rw * rh)
    val rPlane = ByteArray(rw * rh)
    val gPlane = ByteArray(rw * rh)
    val bPlane = ByteArray(rw * rh)

    var dstIdx = 0
    for (y in minY..maxY) {
      val rowOff = y * bw
      for (x in minX..maxX) {
        val px = pixels[rowOff + x]
        aPlane[dstIdx] = ((px ushr 24) and 0xFF).toByte()
        rPlane[dstIdx] = ((px ushr 16) and 0xFF).toByte()
        gPlane[dstIdx] = ((px ushr 8) and 0xFF).toByte()
        bPlane[dstIdx] = (px and 0xFF).toByte()
        dstIdx++
      }
    }

    val channels = listOf(
      (-1).toShort() to encodePackBitsChannel(aPlane, rw, rh),
      0.toShort() to encodePackBitsChannel(rPlane, rw, rh),
      1.toShort() to encodePackBitsChannel(gPlane, rw, rh),
      2.toShort() to encodePackBitsChannel(bPlane, rw, rh)
    )

    return PsdLayerRecord(
      name = name,
      top = minY,
      left = minX,
      bottom = maxY + 1,
      right = maxX + 1,
      blendKey = explicitBlendKey,
      opacityByte = (opacity * 255f).roundToInt().coerceIn(0, 255),
      visible = visible,
      channels = channels
    )
  }

  private fun writePsdBinary(
    width: Int,
    height: Int,
    records: List<PsdLayerRecord>,
    composite: Bitmap,
    out: OutputStream
  ) {
    val dos = DataOutputStream(out)

    // 1. File Header (26 bytes)
    dos.writeBytes("8BPS")
    dos.writeShort(1) // Version 1 (PSD)
    dos.write(ByteArray(6)) // Reserved
    dos.writeShort(4) // 4 channels: R, G, B, A
    dos.writeInt(height)
    dos.writeInt(width)
    dos.writeShort(8) // 8-bit depth
    dos.writeShort(3) // RGB Color Mode

    // 2. Color Mode Data Section (empty)
    dos.writeInt(0)

    // 3. Image Resources Section (empty)
    dos.writeInt(0)

    // 4. Layer and Mask Information Section
    val layerInfoBytes = ByteArrayOutputStream()
    val li = DataOutputStream(layerInfoBytes)

    // Negative layer count indicates merged composite contains alpha channel
    li.writeShort(-records.size)

    // Layer records
    for (rec in records) {
      li.writeInt(rec.top)
      li.writeInt(rec.left)
      li.writeInt(rec.bottom)
      li.writeInt(rec.right)
      li.writeShort(rec.channels.size)
      for ((chId, chData) in rec.channels) {
        li.writeShort(chId.toInt())
        li.writeInt(chData.size)
      }
      li.writeBytes("8BIM")
      li.writeBytes(rec.blendKey.padEnd(4, ' ').take(4))
      li.writeByte(rec.opacityByte)
      li.writeByte(0) // clipping = base
      // Bit 1 (0x02): hidden when !visible. Bit 3+4 (0x18): pixel data irrelevant for dividers
      val flags = (if (!rec.visible) 0x02 else 0) or (if (rec.isSectionDivider) 0x18 else 0)
      li.writeByte(flags)
      li.writeByte(0) // filler

      // Extra data
      val extraBytes = ByteArrayOutputStream()
      val ex = DataOutputStream(extraBytes)
      ex.writeInt(0) // Layer mask data length
      ex.writeInt(0) // Blending ranges length

      // Pascal string name padded to multiple of 4
      val asciiName = rec.name.map { if (it.code in 32..126) it.code.toByte() else '?'.code.toByte() }
        .take(255).toByteArray()
      val nameRawLen = 1 + asciiName.size
      val namePad = (4 - (nameRawLen % 4)) % 4
      ex.writeByte(asciiName.size)
      ex.write(asciiName)
      if (namePad > 0) ex.write(ByteArray(namePad))

      // Unicode layer name tagged block (`luni`) so Bangla names open accurately in Photoshop/Krita/Photopea
      val utf16 = rec.name.toByteArray(StandardCharsets.UTF_16BE)
      val charCount = utf16.size / 2
      val luniDataLen = 4 + utf16.size
      val luniPad = if (luniDataLen % 2 != 0) 1 else 0
      ex.writeBytes("8BIM")
      ex.writeBytes("luni")
      ex.writeInt(luniDataLen + luniPad)
      ex.writeInt(charCount)
      ex.write(utf16)
      if (luniPad > 0) ex.writeByte(0)

      // Section divider block for groups (`lsct`)
      if (rec.isSectionDivider) {
        ex.writeBytes("8BIM")
        ex.writeBytes("lsct")
        ex.writeInt(4)
        ex.writeInt(rec.dividerType)
      }

      val extraArr = extraBytes.toByteArray()
      li.writeInt(extraArr.size)
      li.write(extraArr)
    }

    // Channel image data
    for (rec in records) {
      for ((_, chData) in rec.channels) {
        li.write(chData)
      }
    }

    val rawLayerInfo = layerInfoBytes.toByteArray()
    val paddedLayerInfoLen = rawLayerInfo.size + (rawLayerInfo.size and 1)

    // Total layer & mask section length = 4 (layerInfoLen) + paddedLayerInfoLen + 4 (globalMaskLen)
    dos.writeInt(4 + paddedLayerInfoLen + 4)
    dos.writeInt(paddedLayerInfoLen)
    dos.write(rawLayerInfo)
    if ((rawLayerInfo.size and 1) != 0) dos.writeByte(0)
    dos.writeInt(0) // Global layer mask info length

    // 5. Image Data Section (merged composite RGBA planar PackBits RLE)
    val cPixels = IntArray(width * height)
    composite.getPixels(cPixels, 0, width, 0, 0, width, height)
    val rPlane = ByteArray(width * height)
    val gPlane = ByteArray(width * height)
    val bPlane = ByteArray(width * height)
    val aPlane = ByteArray(width * height)
    for (i in cPixels.indices) {
      val px = cPixels[i]
      rPlane[i] = ((px ushr 16) and 0xFF).toByte()
      gPlane[i] = ((px ushr 8) and 0xFF).toByte()
      bPlane[i] = (px and 0xFF).toByte()
      aPlane[i] = ((px ushr 24) and 0xFF).toByte()
    }

    val compRows = ArrayList<ByteArray>(height * 4)
    for (plane in listOf(rPlane, gPlane, bPlane, aPlane)) {
      for (y in 0 until height) {
        compRows.add(packBitsEncodeRow(plane, y * width, width))
      }
    }
    dos.writeShort(1) // PackBits RLE
    for (row in compRows) {
      dos.writeShort(row.size)
    }
    for (row in compRows) {
      dos.write(row)
    }
    dos.flush()
  }

  private fun encodePackBitsChannel(plane: ByteArray, width: Int, height: Int): ByteArray {
    val bos = ByteArrayOutputStream()
    val dos = DataOutputStream(bos)
    dos.writeShort(1) // compression = 1 (PackBits RLE)
    if (width <= 0 || height <= 0 || plane.isEmpty()) {
      return bos.toByteArray()
    }
    val rows = ArrayList<ByteArray>(height)
    for (y in 0 until height) {
      rows.add(packBitsEncodeRow(plane, y * width, width))
    }
    for (row in rows) {
      dos.writeShort(row.size)
    }
    for (row in rows) {
      dos.write(row)
    }
    return bos.toByteArray()
  }

  /**
   * Standard Apple/Adobe PackBits RLE encoder for a single scanline.
   */
  internal fun packBitsEncodeRow(src: ByteArray, offset: Int, length: Int): ByteArray {
    val out = ByteArrayOutputStream(length)
    var i = offset
    val end = offset + length
    while (i < end) {
      // Check for run of identical bytes
      var runLen = 1
      while (i + runLen < end && runLen < 128 && src[i + runLen] == src[i]) {
        runLen++
      }
      if (runLen >= 3) {
        out.write(257 - runLen) // -(runLen - 1) as unsigned byte
        out.write(src[i].toInt() and 0xFF)
        i += runLen
      } else {
        // Literal sequence
        val litStart = i
        var litLen = 0
        while (i < end && litLen < 128) {
          if (i + 2 < end && src[i] == src[i + 1] && src[i] == src[i + 2]) break
          i++
          litLen++
        }
        out.write(litLen - 1)
        out.write(src, litStart, litLen)
      }
    }
    return out.toByteArray()
  }
}

/**
 * Lightweight PSD binary parser used to verify exported PSD headers, Unicode layer names,
 * groups, blend modes, opacity, visibility flags, and transparency channels.
 */
object PsdInspector {
  data class InspectedLayer(
    val name: String,
    val width: Int,
    val height: Int,
    val blendKey: String,
    val opacity: Int,
    val visible: Boolean,
    val dividerType: Int?, // null = normal pixel layer, 1/2 = group header, 3 = </Layer group>
    val hasAlphaChannel: Boolean
  )

  data class InspectedPsd(
    val signature: String,
    val version: Int,
    val channels: Int,
    val width: Int,
    val height: Int,
    val depth: Int,
    val colorMode: Int,
    val layers: List<InspectedLayer>
  )

  fun inspect(input: InputStream): InspectedPsd {
    val dis = DataInputStream(input)
    val sigBytes = ByteArray(4).also { dis.readFully(it) }
    val sig = String(sigBytes, StandardCharsets.US_ASCII)
    val version = dis.readUnsignedShort()
    dis.skipBytes(6)
    val channels = dis.readUnsignedShort()
    val height = dis.readInt()
    val width = dis.readInt()
    val depth = dis.readUnsignedShort()
    val colorMode = dis.readUnsignedShort()

    // Color mode data
    val colorModeLen = dis.readInt()
    skipFully(dis, colorModeLen.toLong())

    // Image resources
    val imgResLen = dis.readInt()
    skipFully(dis, imgResLen.toLong())

    // Layer and mask info
    val layerMaskLen = dis.readInt()
    val inspectedLayers = mutableListOf<InspectedLayer>()
    if (layerMaskLen > 0) {
      val layerInfoLen = dis.readInt()
      if (layerInfoLen > 0) {
        val rawCount = dis.readShort().toInt()
        val count = kotlin.math.abs(rawCount)
        for (i in 0 until count) {
          val top = dis.readInt()
          val left = dis.readInt()
          val bottom = dis.readInt()
          val right = dis.readInt()
          val chCount = dis.readUnsignedShort()
          var hasAlpha = false
          for (c in 0 until chCount) {
            val chId = dis.readShort().toInt()
            dis.readInt() // ch data len
            if (chId == -1) hasAlpha = true
          }
          val blendSig = ByteArray(4).also { dis.readFully(it) }
          check(String(blendSig, StandardCharsets.US_ASCII) == "8BIM") { "Invalid PSD blend signature" }
          val blendKey = String(ByteArray(4).also { dis.readFully(it) }, StandardCharsets.US_ASCII)
          val opacity = dis.readUnsignedByte()
          dis.readUnsignedByte() // clipping
          val flags = dis.readUnsignedByte()
          val visible = (flags and 0x02) == 0
          dis.readUnsignedByte() // filler

          val extraLen = dis.readInt()
          val extraBuf = ByteArray(extraLen).also { dis.readFully(it) }
          val ex = DataInputStream(extraBuf.inputStream())
          val maskLen = ex.readInt()
          skipFully(ex, maskLen.toLong())
          val brLen = ex.readInt()
          skipFully(ex, brLen.toLong())

          val pLen = ex.readUnsignedByte()
          val pBytes = ByteArray(pLen).also { ex.readFully(it) }
          val pad = (4 - ((1 + pLen) % 4)) % 4
          if (pad > 0) skipFully(ex, pad.toLong())
          var resolvedName = String(pBytes, StandardCharsets.ISO_8859_1)
          var dividerType: Int? = null

          while (ex.available() >= 12) {
            val tagSig = String(ByteArray(4).also { ex.readFully(it) }, StandardCharsets.US_ASCII)
            if (tagSig != "8BIM") break
            val key = String(ByteArray(4).also { ex.readFully(it) }, StandardCharsets.US_ASCII)
            val bLen = ex.readInt()
            val bData = ByteArray(bLen).also { ex.readFully(it) }
            if (key == "luni" && bData.size >= 4) {
              val bIn = DataInputStream(bData.inputStream())
              val uChars = bIn.readInt()
              val byteLen = (uChars * 2).coerceAtMost(bIn.available())
              val uBytes = ByteArray(byteLen).also { bIn.readFully(it) }
              resolvedName = String(uBytes, StandardCharsets.UTF_16BE)
            } else if (key == "lsct" && bData.size >= 4) {
              dividerType = DataInputStream(bData.inputStream()).readInt()
            }
          }

          inspectedLayers.add(
            InspectedLayer(
              name = resolvedName,
              width = (right - left).coerceAtLeast(0),
              height = (bottom - top).coerceAtLeast(0),
              blendKey = blendKey,
              opacity = opacity,
              visible = visible,
              dividerType = dividerType,
              hasAlphaChannel = hasAlpha
            )
          )
        }
      }
    }

    return InspectedPsd(
      signature = sig,
      version = version,
      channels = channels,
      width = width,
      height = height,
      depth = depth,
      colorMode = colorMode,
      layers = inspectedLayers
    )
  }

  private fun skipFully(dis: DataInputStream, bytes: Long) {
    var remaining = bytes
    while (remaining > 0) {
      val skipped = dis.skip(remaining)
      if (skipped <= 0) {
        if (dis.read() == -1) break
        remaining--
      } else {
        remaining -= skipped
      }
    }
  }
}
