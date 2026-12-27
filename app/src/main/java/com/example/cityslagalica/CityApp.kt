// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.cityslagalica.ui.components.PHOTO_FADE_MS

class CityApp : Application(), ImageLoaderFactory {
    // Firebase šalje fotografije uz zabranu čuvanja, pa bi svaki prikaz čekao server.
    // Nova fotografija uvek dobija novu adresu, tako da sačuvana ne može da zastari.
    override fun newImageLoader() = ImageLoader.Builder(this)
        .respectCacheHeaders(false)
        .crossfade(PHOTO_FADE_MS)
        .build()
}
