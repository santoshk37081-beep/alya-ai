package com.Lia.assistant.voice

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class EncodedImage(
    val mimeType: String = "image/jpeg",
    val base64: String,
    val previewBitmap: Bitmap
)

object ImageEncoder {
    private const val MAX_DIM = 1024
    private const val JPEG_QUALITY = 82

    fun encodeUri(context: Context, uri: Uri): EncodedImage? {
        return try {
            val resolver = context.contentResolver
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > MAX_DIM) {
                val ratio = MAX_DIM.toFloat() / longest.toFloat()
                val w = (decoded.width * ratio).toInt().coerceAtLeast(1)
                val h = (decoded.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(decoded, w, h, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
            val bytes = baos.toByteArray()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

            EncodedImage(
                mimeType = "image/jpeg",
                base64 = b64,
                previewBitmap = scaled
            )
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBitmap(bitmap: Bitmap): EncodedImage? {
        return try {
            val longest = max(bitmap.width, bitmap.height)
            val scaled = if (longest > MAX_DIM) {
                val ratio = MAX_DIM.toFloat() / longest.toFloat()
                val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
                val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bitmap, w, h, true)
            } else {
                bitmap
            }
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, baos)
            val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            EncodedImage(
                mimeType = "image/jpeg",
                base64 = b64,
                previewBitmap = scaled
            )
        } catch (_: Exception) {
            null
        }
    }
}
