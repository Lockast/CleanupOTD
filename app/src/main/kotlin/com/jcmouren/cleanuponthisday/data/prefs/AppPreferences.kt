package com.jcmouren.cleanuponthisday.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val LAST_OPEN_DATE = stringPreferencesKey("last_open_date")
    }

    val reminderEnabled: Flow<Boolean> = context.dataStore.data.map {
        it[Keys.REMINDER_ENABLED] ?: false
    }
    val reminderHour: Flow<Int> = context.dataStore.data.map {
        it[Keys.REMINDER_HOUR] ?: 9
    }
    val reminderMinute: Flow<Int> = context.dataStore.data.map {
        it[Keys.REMINDER_MINUTE] ?: 0
    }
    val lastOpenDate: Flow<String> = context.dataStore.data.map {
        it[Keys.LAST_OPEN_DATE] ?: ""
    }

    suspend fun setReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.REMINDER_ENABLED] = enabled }
    }

    suspend fun setReminderTime(hour: Int, minute: Int) {
        context.dataStore.edit {
            it[Keys.REMINDER_HOUR] = hour
            it[Keys.REMINDER_MINUTE] = minute
        }
    }

    suspend fun setLastOpenDate(date: String) {
        context.dataStore.edit { it[Keys.LAST_OPEN_DATE] = date }
    }
}
