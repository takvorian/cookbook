package de.tiktak.cookbook.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.tiktak.cookbook.AppContainer
import de.tiktak.cookbook.CookbookApplication
import de.tiktak.cookbook.ui.cooking.CookingViewModel
import de.tiktak.cookbook.ui.selection.RecipeSelectionViewModel
import de.tiktak.cookbook.ui.settings.SettingsViewModel

/** Factories that wire view models with the dependencies from [AppContainer]. */
object ViewModelFactories {

    val selection: ViewModelProvider.Factory = viewModelFactory {
        initializer { RecipeSelectionViewModel(container().recipeRepository) }
    }

    val settings: ViewModelProvider.Factory = viewModelFactory {
        initializer { SettingsViewModel(container().settingsRepository) }
    }

    fun cooking(recipeId: Long): ViewModelProvider.Factory = viewModelFactory {
        initializer { CookingViewModel(recipeId, container().recipeRepository, container().settingsRepository) }
    }

    private fun CreationExtras.container(): AppContainer =
        (checkNotNull(this[APPLICATION_KEY]) as CookbookApplication).container
}
