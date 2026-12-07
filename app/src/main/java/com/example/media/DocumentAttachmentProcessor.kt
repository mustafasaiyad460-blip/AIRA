package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

enum class AttachmentKind {
    IMAGE,
    PDF
}

data class ArushiAttachment(
    val id: String = UUID.randomUUID().toString(),
    val displayName: String,
    val kind: AttachmentKind,
    val pageImages: List<ByteArray>,
    val previewBitmap: ImageBitmap?,
    val totalPages: Int,
    val analyzedPages: Int
)

object DocumentAttachmentProcessor {
    private const val MAX_IMAGE_DIMENSION = 1280
    private const val MAX_PDF_PAGES_TO_ANALYZE = 5
    private const val MAX_PDF_PAGE_WIDTH = 1152
    private const val THUMBNAIL_MAX_DIM = 240

    suspend fun processUri(context: Context, uri: Uri): ArushiAttachment = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri).orEmpty().lowercase()
        val displayName = queryDisplayName(context, uri)
        val isPdf = mimeType.contains("pdf") || displayName.endsWith(".pdf", ignoreCase = true)

        if (isPdf) {
            processPdf(context, uri, displayName)
        } else {
            processImage(context, uri, displayName)
        }
    }

    private fun processImage(context: Context, uri: Uri, displayName: String): ArushiAttachment {
        val decoded = decodeOrientedBitmap(context, uri)
            ?: throw IllegalStateException("Could not decode the selected image.")

        val scaled = scaleBitmapDown(decoded, MAX_IMAGE_DIMENSION)
        if (scaled !== decoded) {
            decoded.recycle()
        }

        val jpegBytes = compressJpeg(scaled, quality = 86)
        val thumbBmp = scaleBitmapDown(scaled, THUMBNAIL_MAX_DIM)
        val preview = thumbBmp.asImageBitmap()
        if (thumbBmp !== scaled) {
            scaled.recycle()
        }

        return ArushiAttachment(
            displayName = displayName,
            kind = AttachmentKind.IMAGE,
            pageImages = listOf(jpegBytes),
            previewBitmap = preview,
            totalPages = 1,
            analyzedPages = 1
        )
    }

    private fun processPdf(context: Context, uri: Uri, displayName: String): ArushiAttachment {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Could not open the selected PDF file.")

        pfd.use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                val totalPages = renderer.pageCount
                if (totalPages <= 0) {
                    throw IllegalStateException("The selected PDF has no readable pages.")
                }

                val pagesToRender = totalPages.coerceAtMost(MAX_PDF_PAGES_TO_ANALYZE)
                val encodedPages = mutableListOf<ByteArray>()
                var preview: ImageBitmap? = null

                for (pageIndex in 0 until pagesToRender) {
                    renderer.openPage(pageIndex).use { page ->
                        val scale = (MAX_PDF_PAGE_WIDTH.toFloat() / page.width.coerceAtLeast(1)).coerceIn(1f, 2.5f)
                        val targetW = (page.width * scale).roundToInt().coerceIn(320, 1400)
                        val targetH = (page.height * scale).roundToInt().coerceIn(320, 1800)

                        val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        encodedPages.add(compressJpeg(bmp, quality = 84))

                        if (pageIndex == 0) {
                            val thumb = scaleBitmapDown(bmp, THUMBNAIL_MAX_DIM)
                            preview = thumb.asImageBitmap()
                            if (thumb !== bmp) {
                                bmp.recycle()
                            }
                        } else {
                            bmp.recycle()
                        }
                    }
                }

                return ArushiAttachment(
                    displayName = displayName,
                    kind = AttachmentKind.PDF,
                    pageImages = encodedPages,
                    previewBitmap = preview,
                    totalPages = totalPages,
                    analyzedPages = pagesToRender
                )
            }
        }
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val maxSide = max(info.size.width, info.size.height)
                if (maxSide > MAX_IMAGE_DIMENSION * 2) {
                    val sample = (maxSide / MAX_IMAGE_DIMENSION).coerceAtLeast(1)
                    decoder.setTargetSampleSize(sample)
                }
            }
        } else {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var inSample = 1
            while (maxSide / inSample > MAX_IMAGE_DIMENSION * 2) {
                inSample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = inSample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        }
    }

    private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
        val w = source.width
        val h = source.height
        val currentMax = max(w, h)
        if (currentMax <= maxDimension) return source

        val ratio = maxDimension.toFloat() / currentMax.toFloat()
        val targetW = (w * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (h * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    private fun queryDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) return name
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "Uploaded file"
    }
}
