package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.AttachmentPayload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val MAX_INLINE_BYTES = 15 * 1024 * 1024 // Keep well below 20MB Gemini inline limit
private const val MAX_IMAGE_DIM = 1600

object AttachmentHelper {
    suspend fun loadAttachment(context: Context, uri: Uri): Result<AttachmentPayload> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mimeType = resolver.getType(uri) ?: "application/octet-stream"
                val displayName = resolveDisplayName(context, uri)

                when {
                    mimeType.startsWith("image/") -> {
                        val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@withContext Result.failure(
                                IllegalStateException("Could not read the selected image.")
                            )
                        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                            ?: return@withContext Result.failure(
                                IllegalArgumentException("Unsupported or corrupted image file.")
                            )
                        val scaled = scaleBitmapIfNeeded(decoded)
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
                        if (scaled !== decoded) scaled.recycle()
                        decoded.recycle()
                        val compressed = out.toByteArray()
                        if (compressed.size > MAX_INLINE_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Image is too large after compression (limit 15 MB).")
                            )
                        }
                        Result.success(
                            AttachmentPayload(
                                name = displayName.ifBlank { "Question Image.jpg" },
                                mimeType = "image/jpeg",
                                bytes = compressed,
                                isImage = true
                            )
                        )
                    }

                    mimeType == "application/pdf" || displayName.endsWith(".pdf", ignoreCase = true) -> {
                        val pdfBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@withContext Result.failure(
                                IllegalStateException("Could not read the selected PDF document.")
                            )
                        if (pdfBytes.size > MAX_INLINE_BYTES) {
                            return@withContext Result.failure(
                                IllegalArgumentException("PDF exceeds the 15 MB limit. Please select a smaller file.")
                            )
                        }
                        Result.success(
                            AttachmentPayload(
                                name = displayName.ifBlank { "Document.pdf" },
                                mimeType = "application/pdf",
                                bytes = pdfBytes,
                                isImage = false
                            )
                        )
                    }

                    mimeType.startsWith("text/") ||
                        displayName.endsWith(".txt", ignoreCase = true) ||
                        displayName.endsWith(".md", ignoreCase = true) ||
                        displayName.endsWith(".csv", ignoreCase = true) -> {
                        val textBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: return@withContext Result.failure(
                                IllegalStateException("Could not read the selected text file.")
                            )
                        if (textBytes.size > 2 * 1024 * 1024) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Text document is too large (limit 2 MB).")
                            )
                        }
                        val contentText = textBytes.toString(Charsets.UTF_8)
                        Result.success(
                            AttachmentPayload(
                                name = displayName.ifBlank { "Notes.txt" },
                                mimeType = "text/plain",
                                bytes = textBytes,
                                extractedText = contentText,
                                isImage = false
                            )
                        )
                    }

                    else -> {
                        Result.failure(
                            IllegalArgumentException("Unsupported file type ($mimeType). Please attach an image, PDF, or text file.")
                        )
                    }
                }
            } catch (e: Exception) {
                Result.failure(
                    IllegalStateException(e.localizedMessage ?: "Failed to process the selected file.")
                )
            }
        }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: ""
            }
        }
        return uri.lastPathSegment ?: "Attachment"
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap): Bitmap {
        val maxDim = maxOf(bitmap.width, bitmap.height)
        if (maxDim <= MAX_IMAGE_DIM) return bitmap
        val ratio = MAX_IMAGE_DIM.toFloat() / maxDim.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
