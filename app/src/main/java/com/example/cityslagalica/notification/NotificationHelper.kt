// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.example.cityslagalica.MainActivity
import com.example.cityslagalica.R
import com.example.cityslagalica.data.PlaceState
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.util.QUIZ_UNLOCK_METERS
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.util.formatDistance
import com.example.cityslagalica.util.hasPermission
import com.example.cityslagalica.util.point
import com.example.cityslagalica.util.updateNotified

object NotificationHelper {
    private const val CHANNEL_ID = "poi_proximity_channel"
    private const val NOTIFIED_POIS_KEY = "notified_pois"

    fun createNotificationChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Mesta u blizini", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Javlja kad ste blizu mesta čije pitanje još niste rešili"
            enableVibration(true)
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("location_prefs", Context.MODE_PRIVATE)

    /** Javlja za mesta u blizini čiji kviz korisnik još nije rešio. Pamti šta je javljeno i posle gašenja aplikacije. */
    fun notifyNearby(context: Context, uid: String, location: Location, pois: List<PoiEntity>) {
        if (pois.isEmpty() || !canNotify(context)) return

        val unsolved = pois.filter { it.stateFor(uid) == PlaceState.UNSOLVED }.associateBy { it.firestoreId }
        val distances = unsolved.mapValues { (_, poi) -> distanceMeters(location.point, poi.point) }

        val before = prefs(context).getStringSet(NOTIFIED_POIS_KEY, null).orEmpty()
        val after = updateNotified(before, distances)
        (after - before).forEach { id -> notify(context, unsolved.getValue(id), distances.getValue(id)) }
        if (after != before) prefs(context).edit { putStringSet(NOTIFIED_POIS_KEY, after) }
    }

    fun forgetNotified(context: Context) = prefs(context).edit { remove(NOTIFIED_POIS_KEY) }

    @SuppressLint("MissingPermission") // proverava je notifyNearby
    private fun notify(context: Context, poi: PoiEntity, meters: Double) {
        val openApp = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.accent))
            .setContentTitle(poi.title)
            .setContentText(
                if (meters <= QUIZ_UNLOCK_METERS) "Stigli ste, odgovorite na pitanje"
                else "Još ${formatDistance(meters - QUIZ_UNLOCK_METERS)} do pitanja"
            )
            .setContentIntent(PendingIntent.getActivity(context, 0, openApp, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(poi.firestoreId.hashCode(), notification)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || context.hasPermission(Manifest.permission.POST_NOTIFICATIONS)
}
