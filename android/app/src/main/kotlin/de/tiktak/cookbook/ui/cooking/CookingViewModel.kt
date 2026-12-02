package de.tiktak.cookbook.ui.cooking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.tiktak.cookbook.data.CookOutcome
import de.tiktak.cookbook.data.RecipeRepository
import de.tiktak.cookbook.data.api.CookingResultDto
import de.tiktak.cookbook.data.api.IngredientStockDto
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.StepDto
import de.tiktak.cookbook.data.settings.SettingsRepository
import de.tiktak.cookbook.ui.common.resultOf
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A note that could not be saved yet and can be retried. */
data class PendingNote(val stepId: Long, val text: String, val inputMethod: InputMethod)

/** Outcome of a pantry action, shown once as a snackbar. */
sealed interface PantryMessage {
    data class Booked(val result: CookingResultDto) : PantryMessage

    /** The recipe was booked a short while ago; booking again needs confirmation. */
    data object RecentlyCooked : PantryMessage

    data object Undone : PantryMessage

    data object Failed : PantryMessage
}

data class CookingUiState(
    val loading: Boolean = true,
    val loadFailed: Boolean = false,
    val recipe: RecipeDto? = null,
    /** Page 0 lists all ingredients, page n shows step n. */
    val currentPage: Int = INGREDIENTS_PAGE,
    val keepScreenOn: Boolean = false,
    /** Step whose note sheet is open, `null` when closed. */
    val noteStepId: Long? = null,
    val savingNote: Boolean = false,
    val failedNote: PendingNote? = null,
    /** Servings shown in the selector; `null` while loading or when the recipe cannot be scaled. */
    val servings: Int? = null,
    val servingsChangeFailed: Boolean = false,
    /** Whether the server keeps a pantry (Grocy); enables stock display and the "cooked" button. */
    val pantryEnabled: Boolean = false,
    /** Stock per ingredient position for the shown servings; empty while unknown. */
    val stock: Map<Int, IngredientStockDto> = emptyMap(),
    val cooking: Boolean = false,
    val pantryMessage: PantryMessage? = null,
) {
    val stepCount: Int get() = recipe?.steps?.size ?: 0
    val isLastStep: Boolean get() = stepCount > 0 && currentPage == lastPage
    val pageCount: Int get() = stepCount + LEADING_PAGES
    val lastPage: Int get() = pageCount - 1
    val canGoBack: Boolean get() = currentPage > INGREDIENTS_PAGE
    val canGoForward: Boolean get() = currentPage < lastPage
    val canDecreaseServings: Boolean get() = servings != null && servings > MIN_SERVINGS
    val canIncreaseServings: Boolean get() = servings != null && servings < MAX_SERVINGS

    fun stepAt(page: Int): StepDto? = recipe?.steps?.getOrNull(page - LEADING_PAGES)

    companion object {
        const val INGREDIENTS_PAGE = 0
        const val LEADING_PAGES = 1
        const val MIN_SERVINGS = 1
        const val MAX_SERVINGS = 100
    }
}

class CookingViewModel(
    private val recipeId: Long,
    private val recipes: RecipeRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(CookingUiState())
    val state: StateFlow<CookingUiState> = mutableState.asStateFlow()

    /** The running (or debounced) recipe request; a newer one replaces it. */
    private var loadJob: Job? = null

    init {
        observeKeepScreenOn()
        load()
    }

    /** Loads the recipe with the servings currently chosen (the original ones at first). */
    fun load() = loadRecipe(state.value.servings, delayMillis = 0)

    fun increaseServings() = changeServings(by = 1)

    fun decreaseServings() = changeServings(by = -1)

    fun dismissServingsError() = mutableState.update { it.copy(servingsChangeFailed = false) }

    fun goTo(page: Int) {
        mutableState.update { it.copy(currentPage = page.coerceIn(CookingUiState.INGREDIENTS_PAGE, it.lastPage)) }
    }

    fun next() = goTo(state.value.currentPage + 1)

    fun previous() = goTo(state.value.currentPage - 1)

    fun setKeepScreenOn(enabled: Boolean) {
        mutableState.update { it.copy(keepScreenOn = enabled) }
        viewModelScope.launch { settings.setKeepScreenOn(enabled) }
    }

    fun openNoteSheet(stepId: Long) = mutableState.update { it.copy(noteStepId = stepId) }

    fun dismissNoteSheet() = mutableState.update { it.copy(noteStepId = null) }

    fun saveNote(text: String, dictated: Boolean) {
        val stepId = state.value.noteStepId ?: return
        if (text.isBlank()) return
        val inputMethod = if (dictated) InputMethod.VOICE else InputMethod.TYPED
        submit(PendingNote(stepId, text.trim(), inputMethod))
    }

    fun retryFailedNote() {
        state.value.failedNote?.let(::submit)
    }

    fun discardFailedNote() = mutableState.update { it.copy(failedNote = null) }

    /** Books the recipe as cooked for the chosen servings; [force] books again after a recent booking. */
    fun cook(force: Boolean = false) {
        if (state.value.cooking) return
        val servings = state.value.servings
        mutableState.update { it.copy(cooking = true, pantryMessage = null) }
        viewModelScope.launch {
            val outcome = resultOf { recipes.cook(recipeId, servings, force) }.getOrNull()
            val message = when (outcome) {
                is CookOutcome.Booked -> PantryMessage.Booked(outcome.result)
                CookOutcome.RecentlyCooked -> PantryMessage.RecentlyCooked
                null -> PantryMessage.Failed
            }
            mutableState.update { it.copy(cooking = false, pantryMessage = message) }
            if (outcome is CookOutcome.Booked) loadStock(servings)
        }
    }

    fun undoCooking(logId: Long) {
        viewModelScope.launch {
            val undone = resultOf { recipes.undoCooking(logId) }.isSuccess
            mutableState.update { it.copy(pantryMessage = if (undone) PantryMessage.Undone else PantryMessage.Failed) }
            if (undone) loadStock(state.value.servings)
        }
    }

    fun dismissPantryMessage() = mutableState.update { it.copy(pantryMessage = null) }

    /** Updates the selector at once; the recipe is reloaded after a short pause so rapid taps cause one request. */
    private fun changeServings(by: Int) {
        val current = state.value.servings ?: return
        val target = (current + by).coerceIn(CookingUiState.MIN_SERVINGS, CookingUiState.MAX_SERVINGS)
        if (target == current) return
        mutableState.update { it.copy(servings = target, servingsChangeFailed = false) }
        loadRecipe(target, delayMillis = SERVINGS_DEBOUNCE_MILLIS)
    }

    private fun loadRecipe(servings: Int?, delayMillis: Long) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            delay(delayMillis)
            mutableState.update { it.copy(loading = true, loadFailed = false) }
            val recipe = resultOf { recipes.recipe(recipeId, servings) }.getOrNull()
            mutableState.update { current -> if (recipe == null) current.withLoadFailure() else current.withLoaded(recipe) }
            if (recipe != null) loadStock(servings)
        }
    }

    /** The pantry is optional: without it, or when it fails, the recipe is simply shown without stock. */
    private suspend fun loadStock(servings: Int?) {
        resultOf { recipes.availability(recipeId, servings) }.onSuccess { stock ->
            mutableState.update {
                it.copy(pantryEnabled = stock != null, stock = stock.orEmpty().associateBy(IngredientStockDto::position))
            }
        }
    }

    private fun CookingUiState.withLoaded(loaded: RecipeDto) = copy(
        loading = false,
        loadFailed = false,
        recipe = loaded.withNotesKeptFrom(recipe),
        servings = loaded.displayServings,
    )

    /** Without a recipe the screen shows the error; otherwise the selector falls back to the shown servings. */
    private fun CookingUiState.withLoadFailure() =
        if (recipe == null) {
            copy(loading = false, loadFailed = true)
        } else {
            copy(loading = false, servings = recipe.displayServings, servingsChangeFailed = true)
        }

    private fun submit(note: PendingNote) {
        mutableState.update { it.copy(savingNote = true, failedNote = null, noteStepId = null) }
        viewModelScope.launch {
            val saved = resultOf { recipes.addNote(recipeId, note.stepId, note.text, note.inputMethod) }.getOrNull()
            mutableState.update { current ->
                if (saved == null) {
                    current.copy(savingNote = false, failedNote = note)
                } else {
                    current.copy(savingNote = false, recipe = current.recipe?.withNote(saved))
                }
            }
        }
    }

    private fun observeKeepScreenOn() {
        viewModelScope.launch {
            settings.settings.collect { current -> mutableState.update { it.copy(keepScreenOn = current.keepScreenOn) } }
        }
    }

    companion object {
        const val SERVINGS_DEBOUNCE_MILLIS = 300L
    }
}
