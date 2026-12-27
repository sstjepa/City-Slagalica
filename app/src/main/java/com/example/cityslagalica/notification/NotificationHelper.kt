package com.example.cityslagalica.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import com.example.cityslagalica.MainActivity
import com.example.cityslagalica.data.PoiEntity
import com.example.cityslagalica.util.GeoPoint
import com.example.cityslagalica.util.QUIZ_UNLOCK_METERS
import com.example.cityslagalica.util.distanceMeters
import com.example.cityslagalica.util.updateNotified

object NotificationHelper {
    private const val CHANNEL_ID = "poi_proximity_channel"
    private const val NOTIFIED_POIS_KEY = "notified_pois"
    private const val CHANNEL_NAME = "Obližnje tačke"
    private const val CHANNEL_DESCRIPTION = "Notifikacije kada ste blizu tačaka od interesa"

    fun createNotificationChannel(context: Context) {
        val importance = NotificationManager.IMPORTANCE_HIGH
        val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
            description = CHANNEL_DESCRIPTION
            enableVibration(true)
        }

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    private fun prefs(context: Context) = context.getSharedPreferences("location_prefs", Context.MODE_PRIVATE)

    /** Javlja za mesta u blizini čiji kviz korisnik još nije rešio. Pamti šta je javljeno i posle gašenja aplikacije. */
    @Synchronized
    fun notifyNearby(context: Context, uid: String, location: Location, pois: List<PoiEntity>) {
        if (pois.isEmpty() || !hasNotificationPermission(context)) return

        val me = GeoPoint(location.latitude, location.longitude)
        val unsolved = pois.filter { uid !in it.answeredBy }.associateBy { it.firestoreId }
        val distances = unsolved.mapValues { (_, poi) -> distanceMeters(me, GeoPoint(poi.lat, poi.lng)) }

        val before = prefs(context).getStringSet(NOTIFIED_POIS_KEY, null).orEmpty()
        val after = updateNotified(before, distances)
        (after - before).forEach { id ->
            showPoiProximityNotification(context, unsolved.getValue(id).title, distances.getValue(id), id.hashCode())
        }
        if (after != before) prefs(context).edit { putStringSet(NOTIFIED_POIS_KEY, after) }
    }

    fun forgetNotified(context: Context) = prefs(context).edit { remove(NOTIFIED_POIS_KEY) }

    private fun showPoiProximityNotification(context: Context, poiTitle: String, meters: Double, notificationId: Int) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE
        )

        val distance = meters.toInt()
        val hint = if (meters <= QUIZ_UNLOCK_METERS) "Kliknite da otvorite kviz i osvojite poene!"
        else "Priđite na ${QUIZ_UNLOCK_METERS.toInt()}m da otključate kviz."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_map)
            .setContentTitle("🎯 Blizu ste tačke!")
            .setContentText("$poiTitle je samo ${distance}m daleko!")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Tačka '$poiTitle' je na samo ${distance}m od vas. $hint")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setVibrate(longArrayOf(0, 500, 200, 500))
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (e: SecurityException) {
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
