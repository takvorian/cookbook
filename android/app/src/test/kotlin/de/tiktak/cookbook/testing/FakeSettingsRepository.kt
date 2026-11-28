package de.tiktak.cookbook.testing

import de.tiktak.cookbook.data.settings.Settings
import de.tiktak.cookbook.data.settings.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeSettingsRepository(initial: Settings = Settings()) : SettingsRepository {

    override val settings = MutableStateFlow(initial)

    override suspend fun saveConnection(serverUrl: String, apiKey: String) =
        settings.update { it.copy(serverUrl = serverUrl, apiKey = apiKey) }

    override suspend fun setKeepScreenOn(enabled: Boolean) = settings.update { it.copy(keepScreenOn = enabled) }
}
