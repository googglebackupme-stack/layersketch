package com.example.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import com.example.data.DraftSnapshot
import com.example.model.FileExportFormat
import com.example.model.Layer
import com.example.model.PdfPageSizePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

data class SingleFileExportResult(
  val success: Boolean,
  val uri: Uri? = null,
  val fileName: String = "",
  val mimeType: String = "",
  val noteBn: String? = null,
  val errorBn: String? = null
)

/**
 * Atomic file exporter for PNG, JPG, Transparent PNG, single PDF, multi-page Album PDF, and layered PSD.
 * Guarantees no partial/corrupt files survive on cancellation or failure and auto-numbers duplicate names.
 */
object FileExportEngine {
  const val BASE_PICTURES_DIR = "mahfujdrawing"

  fun queryExistingMediaNames(context: Context, relativeSubFolder: String = BASE_PICTURES_DIR): Set<String> {
    val names = mutableSetOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val cleanSub = relativeSubFolder.trim('/')
      val proj = arrayOf(MediaStore.MediaColumns.DISPLAY_NAME)
      val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
      val args = arrayOf("${Environment.DIRECTORY_PICTURES}/$cleanSub%")
      try {
        context.contentResolver.query(
          MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
          proj,
          selection,
          args,
          null
        )?.use { cursor ->
          val idx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
          while (cursor.moveToNext()) {
            cursor.getString(idx)?.let { names.add(it) }
          }
        }
      } catch (_: Exception) {}
      try {
        context.contentResolver.query(
          MediaStore.Downloads.EXTERNAL_CONTENT_URI,
          proj,
          "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
          arrayOf("${Environment.DIRECTORY_DOWNLOADS}/$cleanSub%"),
          null
        )?.use { cursor ->
          val idx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
          while (cursor.moveToNext()) {
            cursor.getString(idx)?.let { names.add(it) }
          }
        }
      } catch (_: Exception) {}
    }
    return names
  }

  /**
   * Saves a single file into MediaStore (`Pictures/mahfujdrawing/...` for images,
   * `Downloads/mahfujdrawing/...` for PDF/PSD) atomically via IS_PENDING on API 29+.
   */
  suspend fun exportLayersToFormat(
    context: Context,
    title: String,
    format: FileExportFormat,
    layers: List<Layer>,
    paperWidth: Int,
    paperHeight: Int,
    canvasColor: Color? = null,
    canvasBgImage: ImageBitmap? = null,
    pdfPageSize: PdfPageSizePreset = PdfPageSizePreset.IMAGE_FIT,
    includePdfTitle: Boolean = true,
    subFolder: String = BASE_PICTURES_DIR,
    customTreeUri: Uri? = null,
    overrideFileName: String? = null
  ): SingleFileExportResult = withContext(Dispatchers.IO) {
    val existing = if (customTreeUri == null) queryExistingMediaNames(context, subFolder) else emptySet()
    val rawName = overrideFileName ?: CanvasExportRenderer.sanitizeBanglaFileName(title, format.extension)
    val finalName = if (customTreeUri == null) CanvasExportRenderer.resolveUniqueFileName(rawName, existing) else rawName

    var createdMediaUri: Uri? = null
    var createdTreeDocUri: Uri? = null
    val isImageCollection = format == FileExportFormat.PNG ||
      format == FileExportFormat.JPG ||
      format == FileExportFormat.TRANSPARENT_PNG

    try {
      coroutineContext.ensureActive()
      val targetUri: Uri
      val isPendingSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && customTreeUri == null

      if (customTreeUri != null) {
        val docId = DocumentsContract.getTreeDocumentId(customTreeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(customTreeUri, docId)
        val created = DocumentsContract.createDocument(context.contentResolver, parentDocUri, format.mimeType, finalName)
          ?: return@withContext SingleFileExportResult(success = false, errorBn = "নির্বাচিত ফোল্ডারে ফাইল তৈরি করা যায়নি।")
        createdTreeDocUri = created
        targetUri = created
      } else {
        targetUri = createAtomicMediaUri(context, finalName, format.mimeType, subFolder, isImageCollection)
          ?: return@withContext SingleFileExportResult(success = false, errorBn = "ফাইল সংরক্ষণের জায়গা তৈরি করা যায়নি।")
        createdMediaUri = targetUri
      }

      var noteBn: String? = null
      context.contentResolver.openOutputStream(targetUri)?.use { out ->
        when (format) {
          FileExportFormat.PNG -> {
            val bmp = CanvasExportRenderer.renderComposite(
              context, layers, paperWidth, paperHeight, canvasColor, canvasBgImage, includeBackground = true
            )
            try {
              coroutineContext.ensureActive()
              bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            } finally {
              bmp.recycle()
            }
          }
          FileExportFormat.TRANSPARENT_PNG -> {
            val bmp = CanvasExportRenderer.renderComposite(
              context, layers, paperWidth, paperHeight, canvasColor, canvasBgImage, includeBackground = false
            )
            try {
              coroutineContext.ensureActive()
              bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            } finally {
              bmp.recycle()
            }
          }
          FileExportFormat.JPG -> {
            val bmp = CanvasExportRenderer.renderComposite(
              context, layers, paperWidth, paperHeight, canvasColor, canvasBgImage, includeBackground = true
            )
            try {
              coroutineContext.ensureActive()
              bmp.compress(Bitmap.CompressFormat.JPEG, 94, out)
            } finally {
              bmp.recycle()
            }
          }
          FileExportFormat.PDF_SINGLE -> {
            val bmp = CanvasExportRenderer.renderComposite(
              context, layers, paperWidth, paperHeight, canvasColor, canvasBgImage, includeBackground = true
            )
            try {
              coroutineContext.ensureActive()
              PdfExportEngine.writePdf(
                context = context,
                pages = listOf(PdfExportEngine.PdfPageEntry(title = title, bitmap = bmp)),
                pageSizePreset = pdfPageSize,
                includeTitle = includePdfTitle,
                outputStream = out
              )
            } finally {
              bmp.recycle()
            }
          }
          FileExportFormat.PSD -> {
            coroutineContext.ensureActive()
            val psdRes = PsdWriter.writeLayeredPsd(
              context = context,
              layers = layers,
              paperWidth = paperWidth,
              paperHeight = paperHeight,
              canvasColor = canvasColor,
              canvasBgImage = canvasBgImage,
              outputStream = out
            )
            noteBn = buildString {
              append("${toBanglaDigits(psdRes.exportedLayerCount)}টি লেয়ার")
              if (psdRes.exportedGroupCount > 0) {
                append(" ও ${toBanglaDigits(psdRes.exportedGroupCount)}টি গ্রুপ")
              }
              append(" সংরক্ষিত")
              if (psdRes.fallbackBlendCount > 0) {
                append(" • ${toBanglaDigits(psdRes.fallbackBlendCount)}টি ব্লেন্ড মোড Normal হিসেবে রাখা হয়েছে")
              }
            }
          }
          FileExportFormat.PDF_ALBUM -> {
            // Single-draft fallback delegates to single PDF
            val bmp = CanvasExportRenderer.renderComposite(
              context, layers, paperWidth, paperHeight, canvasColor, canvasBgImage, includeBackground = true
            )
            try {
              PdfExportEngine.writePdf(
                context = context,
                pages = listOf(PdfExportEngine.PdfPageEntry(title = title, bitmap = bmp)),
                pageSizePreset = pdfPageSize,
                includeTitle = includePdfTitle,
                outputStream = out
              )
            } finally {
              bmp.recycle()
            }
          }
        }
        out.flush()
      } ?: throw IllegalStateException("OutputStream unavailable")

      coroutineContext.ensureActive()

      if (isPendingSupported) {
        val doneValues = ContentValues().apply {
          put(MediaStore.MediaColumns.IS_PENDING, 0)
        }
        context.contentResolver.update(targetUri, doneValues, null, null)
      }

      SingleFileExportResult(
        success = true,
        uri = targetUri,
        fileName = finalName,
        mimeType = format.mimeType,
        noteBn = noteBn
      )
    } catch (ce: CancellationException) {
      cleanupPartialUri(context, createdMediaUri, createdTreeDocUri)
      throw ce
    } catch (e: Exception) {
      e.printStackTrace()
      cleanupPartialUri(context, createdMediaUri, createdTreeDocUri)
      SingleFileExportResult(
        success = false,
        errorBn = e.localizedMessage?.take(80)?.let { "রপ্তানি ব্যর্থ: $it" }
          ?: "ফাইলটি তৈরি করা যায়নি। আবার চেষ্টা করুন।"
      )
    }
  }

  /**
   * Exports multiple drafts into a single multi-page Album PDF atomically.
   */
  suspend fun exportAlbumPdf(
    context: Context,
    albumTitle: String,
    snapshots: List<DraftSnapshot>,
    pageSizePreset: PdfPageSizePreset,
    includeTitles: Boolean,
    subFolder: String = BASE_PICTURES_DIR,
    customTreeUri: Uri? = null,
    onPageProgress: (current: Int, total: Int, title: String) -> Unit = { _, _, _ -> }
  ): SingleFileExportResult = withContext(Dispatchers.IO) {
    if (snapshots.isEmpty()) {
      return@withContext SingleFileExportResult(success = false, errorBn = "অ্যালবামের জন্য অন্তত একটি কাজ বাছাই করুন।")
    }
    val existing = if (customTreeUri == null) queryExistingMediaNames(context, subFolder) else emptySet()
    val desired = CanvasExportRenderer.sanitizeBanglaFileName(albumTitle.ifBlank { "আঁকিবুঁকি_অ্যালবাম" }, "pdf")
    val finalName = if (customTreeUri == null) CanvasExportRenderer.resolveUniqueFileName(desired, existing) else desired

    var createdMediaUri: Uri? = null
    var createdTreeDocUri: Uri? = null
    val renderedPages = mutableListOf<PdfExportEngine.PdfPageEntry>()

    try {
      snapshots.forEachIndexed { idx, snap ->
        coroutineContext.ensureActive()
        onPageProgress(idx + 1, snapshots.size, snap.title)
        val bmp = CanvasExportRenderer.renderComposite(
          context = context,
          layers = snap.layers,
          paperWidth = snap.canvasSize.width.toInt(),
          paperHeight = snap.canvasSize.height.toInt(),
          canvasColor = snap.canvasBackgroundColor,
          includeBackground = true,
          maxDimension = 1800
        )
        renderedPages.add(PdfExportEngine.PdfPageEntry(title = snap.title, bitmap = bmp))
      }

      coroutineContext.ensureActive()
      val targetUri: Uri
      if (customTreeUri != null) {
        val docId = DocumentsContract.getTreeDocumentId(customTreeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(customTreeUri, docId)
        val created = DocumentsContract.createDocument(context.contentResolver, parentDocUri, "application/pdf", finalName)
          ?: return@withContext SingleFileExportResult(success = false, errorBn = "নির্বাচিত ফোল্ডারে PDF তৈরি করা যায়নি।")
        createdTreeDocUri = created
        targetUri = created
      } else {
        targetUri = createAtomicMediaUri(context, finalName, "application/pdf", subFolder, isImage = false)
          ?: return@withContext SingleFileExportResult(success = false, errorBn = "PDF সংরক্ষণের জায়গা তৈরি করা যায়নি।")
        createdMediaUri = targetUri
      }

      val exportJob = coroutineContext[kotlinx.coroutines.Job]
      context.contentResolver.openOutputStream(targetUri)?.use { out ->
        PdfExportEngine.writePdf(
          context = context,
          pages = renderedPages,
          pageSizePreset = pageSizePreset,
          includeTitle = includeTitles,
          outputStream = out,
          checkCancelled = {
            if (exportJob?.isActive == false) throw CancellationException("Album PDF cancelled")
          }
        )
        out.flush()
      } ?: throw IllegalStateException("OutputStream unavailable")

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && customTreeUri == null) {
        context.contentResolver.update(
          targetUri,
          ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
          null,
          null
        )
      }

      SingleFileExportResult(
        success = true,
        uri = targetUri,
        fileName = finalName,
        mimeType = "application/pdf",
        noteBn = "${toBanglaDigits(renderedPages.size)} পাতার অ্যালবাম PDF তৈরি হয়েছে"
      )
    } catch (ce: CancellationException) {
      cleanupPartialUri(context, createdMediaUri, createdTreeDocUri)
      throw ce
    } catch (e: Exception) {
      e.printStackTrace()
      cleanupPartialUri(context, createdMediaUri, createdTreeDocUri)
      SingleFileExportResult(
        success = false,
        errorBn = "অ্যালবাম PDF তৈরি করা যায়নি। আবার চেষ্টা করুন।"
      )
    } finally {
      renderedPages.forEach { if (!it.bitmap.isRecycled) it.bitmap.recycle() }
    }
  }

  private fun createAtomicMediaUri(
    context: Context,
    fileName: String,
    mimeType: String,
    subFolder: String,
    isImage: Boolean
  ): Uri? {
    val cleanSub = subFolder.trim('/')
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val rootDir = if (isImage) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
      val collection = if (isImage) {
        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
      } else {
        MediaStore.Downloads.EXTERNAL_CONTENT_URI
      }
      val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
        put(MediaStore.MediaColumns.RELATIVE_PATH, "$rootDir/$cleanSub")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
      }
      context.contentResolver.insert(collection, values)
    } else {
      val dirRoot = if (isImage) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_DOWNLOADS
      @Suppress("DEPRECATION")
      val dir = File(Environment.getExternalStoragePublicDirectory(dirRoot), cleanSub).apply { mkdirs() }
      val file = File(dir, fileName)
      FileOutputStream(file).close()
      Uri.fromFile(file)
    }
  }

  private fun cleanupPartialUri(context: Context, mediaUri: Uri?, treeDocUri: Uri?) {
    if (mediaUri != null) {
      try {
        if (mediaUri.scheme == "file") {
          mediaUri.path?.let { File(it).delete() }
        } else {
          context.contentResolver.delete(mediaUri, null, null)
        }
      } catch (_: Exception) {}
    }
    if (treeDocUri != null) {
      try {
        DocumentsContract.deleteDocument(context.contentResolver, treeDocUri)
      } catch (_: Exception) {}
    }
  }

  fun shareExportedFile(context: Context, uri: Uri, mimeType: String, title: String) {
    try {
      val intent = Intent.createChooser(
        Intent(Intent.ACTION_SEND).apply {
          type = mimeType
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, title)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        },
        "ফাইল শেয়ার করুন"
      )
      context.startActivity(intent)
    } catch (_: Exception) {
      Toast.makeText(context, "শেয়ার করা যায়নি", Toast.LENGTH_SHORT).show()
    }
  }
}
