package org.umn.tanipadu.data.local

import android.content.Context
import java.io.IOException
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.ThemeMode

private val Context.taniPreferences by preferencesDataStore("tani_session")

internal class SessionPreferences(context: Context) {
    private val store = context.taniPreferences
    private val userKey = stringPreferencesKey("last_user")
    private val roleKey = stringPreferencesKey("role")
    private val themeKey = stringPreferencesKey("theme")
    private val notificationKey = booleanPreferencesKey("notifications_requested")
    private val preferences = store.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val theme = preferences.map { values ->
        ThemeMode.entries.firstOrNull { it.name == values[themeKey] } ?: ThemeMode.SISTEM
    }

    suspend fun user() = preferences.first()[userKey]

    suspend fun session(id: String?, role: Role?) {
        store.edit { values ->
            if (id == null) values.remove(userKey) else values[userKey] = id
            if (role == null) values.remove(roleKey) else values[roleKey] = role.name
        }
    }

    suspend fun setTheme(mode: ThemeMode) {
        store.edit { it[themeKey] = mode.name }
    }

    suspend fun requestNotifications(): Boolean {
        var first = false
        store.edit {
            first = it[notificationKey] != true
            it[notificationKey] = true
        }
        return first
    }
}
