package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

object ImageUtils {
    suspend fun compressUriToDataUrl(context: Context, uri: Uri, maxSize: Int = 260): String? =
        withContext(Dispatchers.IO) {
            try {
                val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: return@withContext null

                val w = decoded.width
                val h = decoded.height
                val scaled = if (w > maxSize || h > maxSize) {
                    val (targetW, targetH) = if (w > h) {
                        maxSize to ((h * maxSize.toFloat()) / w).roundToInt().coerceAtLeast(1)
                    } else {
                        ((w * maxSize.toFloat()) / h).roundToInt().coerceAtLeast(1) to maxSize
                    }
                    Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                } else {
                    decoded
                }

                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                if (scaled !== decoded) scaled.recycle()
                decoded.recycle()
                val encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                "data:image/jpeg;base64,$encoded"
            } catch (_: Exception) {
                null
            }
        }
}
