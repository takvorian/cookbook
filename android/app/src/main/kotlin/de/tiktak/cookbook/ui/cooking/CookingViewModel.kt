package de.tiktak.cookbook.ui.cooking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import de.tiktak.cookbook.data.RecipeRepository
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.StepDto
import de.tiktak.cookbook.data.settings.SettingsRepository
import de.tiktak.cookbook.ui.common.resultOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A note that could not be saved yet and can be retried. */
data class PendingNote(val stepId: Long, val text: String, val inputMethod: InputMethod)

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
) {
    val stepCount: Int get() = recipe?.steps?.size ?: 0
    val pageCount: Int get() = stepCount + LEADING_PAGES
    val lastPage: Int get() = pageCount - 1
    val canGoBack: Boolean get() = currentPage > INGREDIENTS_PAGE
    val canGoForward: Boolean get() = currentPage < lastPage

    fun stepAt(page: Int): StepDto? = recipe?.steps?.getOrNull(page - LEADING_PAGES)

    companion object {
        const val INGREDIENTS_PAGE = 0
        const val LEADING_PAGES = 1
    }
}

class CookingViewModel(
    private val recipeId: Long,
    private val recipes: RecipeRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val mutableState = MutableStateFlow(CookingUiState())
    val state: StateFlow<CookingUiState> = mutableState.asStateFlow()

    init {
        observeKeepScreenOn()
        load()
    }

    fun load() {
        mutableState.update { it.copy(loading = true, loadFailed = false) }
        viewModelScope.launch {
            val recipe = resultOf { recipes.recipe(recipeId) }.getOrNull()
            mutableState.update {
                it.copy(loading = false, loadFailed = recipe == null, recipe = recipe ?: it.recipe)
            }
        }
    }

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
}

