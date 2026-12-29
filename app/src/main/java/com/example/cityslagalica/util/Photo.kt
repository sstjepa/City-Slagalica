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
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Fotografija za slanje: JPEG od najviše [maxSide] piksela u Base64. Manja je samo da bi brže stigla. Proverava je, konačno
 * smanjuje i čuva server, vidi functions/photo.js.
 */
suspend fun encodePhoto(context: Context, uri: Uri, maxSide: Int): String = withContext(Dispatchers.IO) {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = maxSide / maxOf(info.size.width, info.size.height).toFloat()
        if (scale < 1) {
            decoder.setTargetSize(
                (info.size.width * scale).toInt().coerceAtLeast(1),
                (info.size.height * scale).toInt().coerceAtLeast(1)
            )
        }
    }
    // Server čuva istim kvalitetom, pa se drugi put ne gubi skoro ništa, a sa 90 bi se slalo 40% više
    val jpeg = ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
    Base64.encodeToString(jpeg, Base64.NO_WRAP)
}

/** Mutan pregled od 24 piksela, koji server pravi za svako mesto sa fotografijom. */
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
