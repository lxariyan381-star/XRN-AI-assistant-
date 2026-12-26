package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.XrnModelOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.xrnDataStore: DataStore<Preferences> by preferencesDataStore(name = "xrn_prefs")

class ThemePreferences(private val context: Context) {
    private val keyDarkTheme = booleanPreferencesKey("dark_theme_enabled")
    private val keyPreferredModel = stringPreferencesKey("preferred_model_id")
    private val keyLandingSeen = booleanPreferencesKey("landing_seen")

    val darkThemeEnabled: Flow<Boolean> = context.xrnDataStore.data.map { prefs ->
        prefs[keyDarkTheme] ?: true // Deep navy dark theme default
    }

    val preferredModelId: Flow<String> = context.xrnDataStore.data.map { prefs ->
        val raw = prefs[keyPreferredModel]
        XrnModelOption.fromId(raw).id
    }

    val landingSeen: Flow<Boolean> = context.xrnDataStore.data.map { prefs ->
        prefs[keyLandingSeen] ?: false
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.xrnDataStore.edit { prefs ->
            prefs[keyDarkTheme] = enabled
        }
    }

    suspend fun setPreferredModel(modelId: String) {
        context.xrnDataStore.edit { prefs ->
            prefs[keyPreferredModel] = XrnModelOption.fromId(modelId).id
        }
    }

    suspend fun setLandingSeen(seen: Boolean) {
        context.xrnDataStore.edit { prefs ->
            prefs[keyLandingSeen] = seen
        }
    }
}
