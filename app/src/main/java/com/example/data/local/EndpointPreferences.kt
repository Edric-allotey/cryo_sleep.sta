package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.modPreferencesDataStore by preferencesDataStore(name = "cryobag_mod_prefs")

class EndpointPreferences(private val context: Context) {
    private object Keys {
        val ACTIVE_PROFILE_ID = longPreferencesKey("active_profile_id")
    }

    val activeProfileIdFlow: Flow<Long> = context.modPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_PROFILE_ID] ?: 1L
    }

    suspend fun setActiveProfileId(profileId: Long) {
        context.modPreferencesDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_PROFILE_ID] = profileId
        }
    }
}
