package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

data class EncodedImageResult(
    val openAiDataUrl: String,
    val firestorePreviewBase64: String,
    val previewBytes: ByteArray
)

object ImageEncoder {
    suspend fun encodeFromUri(context: Context, uri: Uri): EncodedImageResult? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.applicationContext.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }

                val maxOriginalDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
                var sampleSize = 1
                while (maxOriginalDim / sampleSize > 1600) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val decoded = resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@runCatching null

                // 1. High-detail bitmap for OpenAI Vision (max 1024px)
                val visionBitmap = scaleDown(decoded, 1024)
                val visionBytes = compressJpeg(visionBitmap, 82)
                val openAiBase64 = Base64.encodeToString(visionBytes, Base64.NO_WRAP)

                // 2. Compact thumbnail for Firestore history preview (max 360px, < 120KB)
                val thumbBitmap = scaleDown(visionBitmap, 360)
                var quality = 68
                var thumbBytes = compressJpeg(thumbBitmap, quality)
                while (thumbBytes.size > 90_000 && quality > 30) {
                    quality -= 10
                    thumbBytes = compressJpeg(thumbBitmap, quality)
                }
                val thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)

                if (thumbBitmap !== visionBitmap) thumbBitmap.recycle()
                if (visionBitmap !== decoded) visionBitmap.recycle()
                decoded.recycle()

                EncodedImageResult(
                    openAiDataUrl = "data:image/jpeg;base64,$openAiBase64",
                    firestorePreviewBase64 = thumbBase64,
                    previewBytes = thumbBytes
                )
            }.getOrNull()
        }

    fun decodeBase64Bytes(base64String: String?): ByteArray? {
        if (base64String.isNullOrBlank()) return null
        return runCatching { Base64.decode(base64String, Base64.DEFAULT) }.getOrNull()
    }

    private fun scaleDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / max(width, height).toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
