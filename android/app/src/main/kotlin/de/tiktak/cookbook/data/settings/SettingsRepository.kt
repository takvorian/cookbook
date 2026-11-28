package de.tiktak.cookbook.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val serverUrl: String = "",
    val apiKey: String = "",
    /** Whether the cooking screen keeps the display on. */
    val keepScreenOn: Boolean = true,
) {
    val isConfigured: Boolean get() = serverUrl.isNotBlank() && apiKey.isNotBlank()
}

interface SettingsRepository {

    val settings: Flow<Settings>

    suspend fun saveConnection(serverUrl: String, apiKey: String)

    suspend fun setKeepScreenOn(enabled: Boolean)
}

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {

    private val dataStore = context.dataStore

    override val settings: Flow<Settings> = dataStore.data.map { preferences ->
        Settings(
            serverUrl = preferences[SERVER_URL].orEmpty(),
            apiKey = preferences[API_KEY].orEmpty(),
            keepScreenOn = preferences[KEEP_SCREEN_ON] ?: Settings().keepScreenOn,
        )
    }

    override suspend fun saveConnection(serverUrl: String, apiKey: String) {
        dataStore.edit { preferences ->
            preferences[SERVER_URL] = serverUrl.trim()
            preferences[API_KEY] = apiKey.trim()
        }
    }

    override suspend fun setKeepScreenOn(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[KEEP_SCREEN_ON] = enabled }
    }

    private companion object {
        val SERVER_URL = stringPreferencesKey("server_url")
        val API_KEY = stringPreferencesKey("api_key")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    }
}
