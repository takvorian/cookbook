package de.tiktak.cookbook

import android.content.Context
import de.tiktak.cookbook.data.RecipeRepository
import de.tiktak.cookbook.data.RemoteRecipeRepository
import de.tiktak.cookbook.data.settings.DataStoreSettingsRepository
import de.tiktak.cookbook.data.settings.SettingsRepository

/** Manual dependency container; one instance lives in [CookbookApplication]. */
class AppContainer(context: Context) {

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(context.applicationContext)

    val recipeRepository: RecipeRepository = RemoteRecipeRepository(settingsRepository)
}
