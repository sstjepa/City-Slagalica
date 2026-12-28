// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "user_prefs")
private val SHARE_LOCATION = booleanPreferencesKey("share_location")
private val LAST_LATITUDE = doublePreferencesKey("last_latitude")
private val LAST_LONGITUDE = doublePreferencesKey("last_longitude")

class UserPrefs(private val context: Context) {
    /** Isključeno dok korisnik sam ne pristane. */
    val shareLocation: Flow<Boolean> = context.dataStore.data.map { it[SHARE_LOCATION] ?: false }

    suspend fun setShareLocation(share: Boolean) = edit { it[SHARE_LOCATION] = share }

    suspend fun saveLastLocation(latitude: Double, longitude: Double) = edit {
        it[LAST_LATITUDE] = latitude
        it[LAST_LONGITUDE] = longitude
    }

    suspend fun getLastLocation(): Pair<Double, Double>? {
        val prefs = runCatching { context.dataStore.data.first() }.getOrNull() ?: return null
        return (prefs[LAST_LATITUDE] ?: return null) to (prefs[LAST_LONGITUDE] ?: return null)
    }

    suspend fun clear() = edit { it.clear() }

    // Pun disk ne sme da ugasi aplikaciju
    private suspend fun edit(change: (MutablePreferences) -> Unit) {
        runCatching { context.dataStore.edit { change(it) } }.onFailure { Log.e("UserPrefs", "Error saving preferences", it) }
    }
}
