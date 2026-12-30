package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fahrPrefsDataStore by preferencesDataStore(name = "fahr_driver_prefs")

class LanguageStore(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("app_language")

    val languageFlow: Flow<AppLanguage> = context.fahrPrefsDataStore.data.map { prefs ->
        val raw = prefs[keyLanguage] ?: AppLanguage.DE.code
        AppLanguage.entries.firstOrNull { it.code == raw } ?: AppLanguage.DE
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.fahrPrefsDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }
}
