package de.tiktak.cookbook.ui.selection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.tiktak.cookbook.data.RecipeRepository
import de.tiktak.cookbook.data.api.MealPlanDto
import de.tiktak.cookbook.data.api.RecipeSummaryDto
import de.tiktak.cookbook.ui.common.resultOf
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SelectionTab { THIS_WEEK, ALL_RECIPES }

sealed interface LoadState<out T> {
    data object Loading : LoadState<Nothing>
    data class Loaded<T>(val value: T) : LoadState<T>
    data object Failed : LoadState<Nothing>
}

data class SelectionUiState(
    val tab: SelectionTab = SelectionTab.THIS_WEEK,
    /** Loaded with `null` when the server has no meal plan. */
    val week: LoadState<MealPlanDto?> = LoadState.Loading,
    val query: String = "",
    val recipes: LoadState<List<RecipeSummaryDto>> = LoadState.Loading,
)

@OptIn(FlowPreview::class)
class RecipeSelectionViewModel(private val repository: RecipeRepository) : ViewModel() {

    private val mutableState = MutableStateFlow(SelectionUiState())
    val state: StateFlow<SelectionUiState> = mutableState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            mutableState.map { it.query }
                .distinctUntilChanged()
                .drop(1)
                .debounce(SEARCH_DEBOUNCE_MILLIS)
                .collect { loadRecipes() }
        }
    }

    fun selectTab(tab: SelectionTab) = mutableState.update { it.copy(tab = tab) }

    fun changeQuery(query: String) = mutableState.update { it.copy(query = query) }

    fun refresh() {
        loadWeek()
        loadRecipes()
    }

    private fun loadWeek() {
        mutableState.update { it.copy(week = LoadState.Loading) }
        viewModelScope.launch {
            val result = loadOrFail { repository.currentMealPlan() }
            mutableState.update { it.copy(week = result) }
        }
    }

    private fun loadRecipes() {
        val query = state.value.query
        mutableState.update { it.copy(recipes = LoadState.Loading) }
        viewModelScope.launch {
            val result = loadOrFail { repository.searchRecipes(query) }
            mutableState.update { if (it.query == query) it.copy(recipes = result) else it }
        }
    }

    private suspend fun <T> loadOrFail(block: suspend () -> T): LoadState<T> =
        resultOf(block).fold(onSuccess = { LoadState.Loaded(it) }, onFailure = { LoadState.Failed })

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
