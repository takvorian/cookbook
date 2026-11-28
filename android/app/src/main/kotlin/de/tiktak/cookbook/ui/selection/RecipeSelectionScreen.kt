package de.tiktak.cookbook.ui.selection

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.tiktak.cookbook.R
import de.tiktak.cookbook.data.api.MealPlanDto
import de.tiktak.cookbook.data.api.MealPlanEntryDto
import de.tiktak.cookbook.data.api.RecipeSummaryDto
import de.tiktak.cookbook.ui.common.CenteredHint
import de.tiktak.cookbook.ui.common.ErrorWithRetry
import de.tiktak.cookbook.ui.common.Formatting
import de.tiktak.cookbook.ui.common.LoadingIndicator
import de.tiktak.cookbook.ui.common.currentLocale

@Composable
fun RecipeSelectionScreen(
    viewModel: RecipeSelectionViewModel,
    onRecipeSelected: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    RecipeSelectionContent(
        state = state,
        onTabSelected = viewModel::selectTab,
        onQueryChanged = viewModel::changeQuery,
        onRefresh = viewModel::refresh,
        onRecipeSelected = onRecipeSelected,
        onOpenSettings = onOpenSettings,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeSelectionContent(
    state: SelectionUiState,
    onTabSelected: (SelectionTab) -> Unit,
    onQueryChanged: (String) -> Unit,
    onRefresh: () -> Unit,
    onRecipeSelected: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.action_refresh))
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            TabRow(selectedTabIndex = state.tab.ordinal) {
                SelectionTab.entries.forEach { tab ->
                    Tab(
                        selected = state.tab == tab,
                        onClick = { onTabSelected(tab) },
                        text = { Text(stringResource(tab.titleRes())) },
                    )
                }
            }
            when (state.tab) {
                SelectionTab.THIS_WEEK -> WeekTab(state.week, onRefresh, onRecipeSelected)
                SelectionTab.ALL_RECIPES -> AllRecipesTab(state, onQueryChanged, onRefresh, onRecipeSelected)
            }
        }
    }
}

private fun SelectionTab.titleRes(): Int = when (this) {
    SelectionTab.THIS_WEEK -> R.string.tab_this_week
    SelectionTab.ALL_RECIPES -> R.string.tab_all_recipes
}

@Composable
private fun WeekTab(week: LoadState<MealPlanDto?>, onRetry: () -> Unit, onRecipeSelected: (Long) -> Unit) {
    when (week) {
        LoadState.Loading -> LoadingIndicator()
        LoadState.Failed -> ErrorWithRetry(stringResource(R.string.error_loading), onRetry)
        is LoadState.Loaded -> {
            val plan = week.value
            if (plan == null || plan.entries.isEmpty()) {
                CenteredHint(stringResource(R.string.week_empty))
            } else {
                WeekList(plan, onRecipeSelected)
            }
        }
    }
}

@Composable
private fun WeekList(plan: MealPlanDto, onRecipeSelected: (Long) -> Unit) {
    val locale = currentLocale()
    val days = plan.entries.groupBy { it.date }.toSortedMap()
    LazyColumn(contentPadding = PaddingValues(bottom = 16.dp)) {
        days.forEach { (date, entries) ->
            item(key = date) {
                Text(
                    text = Formatting.day(date, locale),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                )
            }
            items(entries.sortedBy { it.slot }, key = { "${it.date}-${it.slot}" }) { entry ->
                MealEntryItem(entry, onRecipeSelected)
            }
        }
    }
}

@Composable
private fun MealEntryItem(entry: MealPlanEntryDto, onRecipeSelected: (Long) -> Unit) {
    val slot = stringResource(Formatting.slotName(entry.slot))
    val overline = if (entry.leftover) stringResource(R.string.slot_leftover, slot) else slot
    ListItem(
        overlineContent = { Text(overline) },
        headlineContent = { Text(entry.recipeTitle) },
        supportingContent = { Text(pluralStringResource(R.plurals.step_count, entry.stepCount, entry.stepCount)) },
        modifier = Modifier.clickable { onRecipeSelected(entry.recipeId) },
    )
}

@Composable
private fun AllRecipesTab(
    state: SelectionUiState,
    onQueryChanged: (String) -> Unit,
    onRetry: () -> Unit,
    onRecipeSelected: (Long) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChanged,
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
        )
        when (val recipes = state.recipes) {
            LoadState.Loading -> LoadingIndicator()
            LoadState.Failed -> ErrorWithRetry(stringResource(R.string.error_loading), onRetry)
            is LoadState.Loaded ->
                if (recipes.value.isEmpty()) {
                    CenteredHint(stringResource(R.string.recipes_empty))
                } else {
                    RecipeList(recipes.value, onRecipeSelected)
                }
        }
    }
}

@Composable
private fun RecipeList(recipes: List<RecipeSummaryDto>, onRecipeSelected: (Long) -> Unit) {
    LazyColumn {
        items(recipes, key = { it.id }) { recipe ->
            ListItem(
                headlineContent = { Text(recipe.title) },
                supportingContent = {
                    val steps = pluralStringResource(R.plurals.step_count, recipe.stepCount, recipe.stepCount)
                    Text((recipe.categories + steps).joinToString(" · "))
                },
                modifier = Modifier.clickable { onRecipeSelected(recipe.id) },
            )
            HorizontalDivider()
        }
    }
}
