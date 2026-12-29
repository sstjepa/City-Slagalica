// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.scale
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val MAX_SIDE = 1600f

/** The photo as a JPEG of at most 1600 px, without metadata such as the place where it was taken. */
suspend fun compressPhoto(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = MAX_SIDE / maxOf(info.size.width, info.size.height)
        if (scale < 1) {
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1)
            )
        }
    }
    ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
}

private const val THUMB_SIDE = 480f

/** The photo in at most 480 px, for the list and the puzzle. Around 25 KB instead of 300. */
suspend fun encodeThumb(jpeg: ByteArray): ByteArray = withContext(Dispatchers.Default) { shrink(jpeg, THUMB_SIDE, sample = 2, quality = 75) }

private const val PREVIEW_SIDE = 24f

/** The photo in at most 24 px, as Base64. Around 1 KB, so it travels with the place and shows before the photo loads. */
fun encodePreview(jpeg: ByteArray): String {
    return Base64.encodeToString(shrink(jpeg, PREVIEW_SIDE, sample = 8, quality = 60), Base64.NO_WRAP)
}

private fun shrink(jpeg: ByteArray, side: Float, sample: Int, quality: Int): ByteArray {
    val photo = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size, BitmapFactory.Options().apply { inSampleSize = sample })
    val scale = minOf(1f, side / maxOf(photo.width, photo.height))
    val small = photo.scale((photo.width * scale).toInt().coerceAtLeast(1), (photo.height * scale).toInt().coerceAtLeast(1))
    return ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
}

fun decodePreview(preview: String): ImageBitmap? = try {
    val bytes = Base64.decode(preview, Base64.DEFAULT)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    // A few bytes can claim to be a huge image, and it would take all the memory
    if (bounds.outWidth !in 1..64 || bounds.outHeight !in 1..64) null
    else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
} catch (_: IllegalArgumentException) {
    null
}
