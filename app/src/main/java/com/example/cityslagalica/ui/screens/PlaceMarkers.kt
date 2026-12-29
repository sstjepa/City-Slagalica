// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.ui.screens

import android.content.Context
import android.graphics.Paint
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.example.cityslagalica.R
import com.example.cityslagalica.data.PlaceState
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.ui.components.drawPieceMark
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.maps.android.clustering.Cluster
import com.google.maps.android.clustering.ClusterItem
import com.google.maps.android.clustering.ClusterManager
import com.google.maps.android.clustering.view.DefaultClusterRenderer

/** Samo ono što se vidi na mapi. Kad neko drugi odgovori, oznake su i dalje jednake, pa se ne grupišu i ne crtaju ponovo. */
data class PlaceItem(
    val id: String,
    override val title: String,
    override val position: LatLng,
    val state: PlaceState
) : ClusterItem {
    constructor(poi: PoiEntity, state: PlaceState) : this(poi.firestoreId, poi.title, LatLng(poi.lat, poi.lng), state)

    override val snippet: String? = null
    override val zIndex: Float = 0f
}

/** Oznake se crtaju jednom i dele između svih mesta, pa mapa ostaje brza i sa mnogo mesta. */
class MarkerIcons(private val context: Context, private val accent: Color, private val inside: Color) {
    private val density = Density(context)
    private val numbers = mutableMapOf<String, BitmapDescriptor>()
    private val places = mutableMapOf<PlaceState, BitmapDescriptor>()

    fun place(state: PlaceState) = places.getOrPut(state) {
        icon(if (state == PlaceState.UNSOLVED) 42f else 38f) { drawPieceMark(state, accent, inside, stroke = 2.5f.dpToPx()) }
    }

    /** Grupa mesta, sa brojem. */
    fun cluster(count: Int) = numbers.getOrPut("$count") { circle("$count", fill = accent, content = inside) }

    /** Drugi igrač, sa prvim slovom imena. */
    fun player(name: String) = name.take(1).uppercase().let { initial ->
        numbers.getOrPut("@$initial") { circle(initial, fill = inside, content = accent) }
    }

    private fun circle(text: String, fill: Color, content: Color) = icon(42f) {
        val border = 2.5f.dpToPx()
        drawCircle(fill, radius = size.minDimension / 2 - border)
        drawCircle(content, radius = size.minDimension / 2 - border / 2, style = Stroke(border))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = content.toArgb()
            textSize = 16f.dpToPx()
            textAlign = Paint.Align.CENTER
            typeface = ResourcesCompat.getFont(context, R.font.inter)
            fontVariationSettings = "'wght' 600"
        }
        drawContext.canvas.nativeCanvas.drawText(text, center.x, center.y - (paint.ascent() + paint.descent()) / 2, paint)
    }

    private fun Float.dpToPx() = this * density.density

    private fun icon(sizeDp: Float, draw: DrawScope.() -> Unit): BitmapDescriptor {
        val pixels = sizeDp.dpToPx().toInt()
        val image = ImageBitmap(pixels, pixels)
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), Size(pixels.toFloat(), pixels.toFloat()), draw)
        return BitmapDescriptorFactory.fromBitmap(image.asAndroidBitmap())
    }
}

class PlaceRenderer(
    context: Context,
    map: GoogleMap,
    manager: ClusterManager<PlaceItem>,
    private val icons: MarkerIcons
) : DefaultClusterRenderer<PlaceItem>(context, map, manager) {
    override fun onBeforeClusterItemRendered(item: PlaceItem, markerOptions: MarkerOptions) {
        markerOptions.icon(icons.place(item.state)).anchor(.5f, .5f).title(item.title)
    }

    // Mesto ili grupa sa drugačijim izgledom dobija novu oznaku, pa postojeća uvek već ima pravu ikonicu
    override fun onClusterItemUpdated(item: PlaceItem, marker: Marker) = Unit

    override fun onBeforeClusterRendered(cluster: Cluster<PlaceItem>, markerOptions: MarkerOptions) {
        markerOptions.icon(icons.cluster(cluster.size)).anchor(.5f, .5f).contentDescription("Grupa mesta: ${cluster.size}")
    }

    override fun onClusterUpdated(cluster: Cluster<PlaceItem>, marker: Marker) = Unit
}
