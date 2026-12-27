package com.example.cityslagalica.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_prefs")

class UserPrefs(private val context: Context) {
    private val KEY_USERNAME = stringPreferencesKey("username")
    private val KEY_LAST_LATITUDE = doublePreferencesKey("last_latitude")
    private val KEY_LAST_LONGITUDE = doublePreferencesKey("last_longitude")

    val username: Flow<String?> = context.dataStore.data.map { it[KEY_USERNAME] }

    val lastLatitude: Flow<Double?> = context.dataStore.data.map { it[KEY_LAST_LATITUDE] }
    val lastLongitude: Flow<Double?> = context.dataStore.data.map { it[KEY_LAST_LONGITUDE] }

    suspend fun setUsername(name: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USERNAME] = name
        }
    }

    suspend fun clearUsername() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_USERNAME)
        }
    }

    suspend fun saveLastLocation(latitude: Double, longitude: Double) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_LATITUDE] = latitude
            prefs[KEY_LAST_LONGITUDE] = longitude
        }
    }

    suspend fun getLastLocation(): Pair<Double, Double>? {
        val prefs = context.dataStore.data.first()
        val latitude = prefs[KEY_LAST_LATITUDE] ?: return null
        val longitude = prefs[KEY_LAST_LONGITUDE] ?: return null
        return latitude to longitude
    }

    suspend fun clearLastLocation() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_LAST_LATITUDE)
            prefs.remove(KEY_LAST_LONGITUDE)
        }
    }
}
