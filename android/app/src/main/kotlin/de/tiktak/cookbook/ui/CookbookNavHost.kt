package de.tiktak.cookbook.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.tiktak.cookbook.ui.cooking.CookingScreen
import de.tiktak.cookbook.ui.selection.RecipeSelectionScreen
import de.tiktak.cookbook.ui.settings.SettingsScreen

private object Routes {
    const val SELECTION = "selection"
    const val SETTINGS = "settings"
    const val RECIPE_ID = "recipeId"
    const val COOKING = "cooking/{$RECIPE_ID}"

    fun cooking(recipeId: Long) = "cooking/$recipeId"
}

/** Starts with the settings when the server connection is not configured yet. */
@Composable
fun CookbookNavHost(configured: Boolean, navController: NavHostController = rememberNavController()) {
    NavHost(navController, startDestination = if (configured) Routes.SELECTION else Routes.SETTINGS) {
        composable(Routes.SELECTION) {
            RecipeSelectionScreen(
                viewModel = viewModel(factory = ViewModelFactories.selection),
                onRecipeSelected = { navController.navigate(Routes.cooking(it)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            val canNavigateUp = navController.previousBackStackEntry != null
            SettingsScreen(
                viewModel = viewModel(factory = ViewModelFactories.settings),
                canNavigateUp = canNavigateUp,
                onDone = { showSelectionAfterSettings(navController, canNavigateUp) },
            )
        }
        composable(Routes.COOKING, arguments = listOf(navArgument(Routes.RECIPE_ID) { type = NavType.LongType })) {
            val recipeId = checkNotNull(it.arguments?.getLong(Routes.RECIPE_ID))
            CookingScreen(
                viewModel = viewModel(factory = ViewModelFactories.cooking(recipeId)),
                onNavigateUp = { navController.popBackStack() },
            )
        }
    }
}

private fun showSelectionAfterSettings(navController: NavHostController, canNavigateUp: Boolean) {
    if (canNavigateUp) {
        navController.popBackStack()
    } else {
        navController.navigate(Routes.SELECTION) { popUpTo(Routes.SETTINGS) { inclusive = true } }
    }
}
