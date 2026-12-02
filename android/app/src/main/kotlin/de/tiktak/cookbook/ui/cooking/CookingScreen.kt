package de.tiktak.cookbook.ui.cooking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.tiktak.cookbook.R
import de.tiktak.cookbook.data.api.CookingResultDto
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.ui.common.ErrorWithRetry
import de.tiktak.cookbook.ui.common.LoadingIndicator

object CookingTestTags {
    const val NEXT = "cooking_next"
    const val BACK = "cooking_back"
    const val POSITION = "cooking_position"
    const val KEEP_SCREEN_ON = "cooking_keep_screen_on"
    const val SERVINGS_DECREASE = "cooking_servings_decrease"
    const val SERVINGS_INCREASE = "cooking_servings_increase"
    const val SERVINGS_VALUE = "cooking_servings_value"
    const val SERVINGS_HINT = "cooking_servings_hint"
    const val COOKED = "cooking_cooked"

    fun stock(position: Int) = "cooking_stock_$position"
}

/** Callbacks of the cooking screen, bundled to keep signatures short. */
data class CookingActions(
    val onNavigateUp: () -> Unit = {},
    val onRetryLoad: () -> Unit = {},
    val onPageChanged: (Int) -> Unit = {},
    val onNext: () -> Unit = {},
    val onPrevious: () -> Unit = {},
    val onKeepScreenOnChanged: (Boolean) -> Unit = {},
    val onAddNote: (stepId: Long) -> Unit = {},
    val onDismissNote: () -> Unit = {},
    val onSaveNote: (text: String, dictated: Boolean) -> Unit = { _, _ -> },
    val onRetryNote: () -> Unit = {},
    val onDiscardFailedNote: () -> Unit = {},
    val onDecreaseServings: () -> Unit = {},
    val onIncreaseServings: () -> Unit = {},
    val onDismissServingsError: () -> Unit = {},
    val onCook: (force: Boolean) -> Unit = {},
    val onUndoCooking: (logId: Long) -> Unit = {},
    val onDismissPantryMessage: () -> Unit = {},
)

@Composable
fun CookingScreen(viewModel: CookingViewModel, onNavigateUp: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    KeepScreenOn(enabled = state.keepScreenOn)
    CookingContent(
        state = state,
        actions = CookingActions(
            onNavigateUp = onNavigateUp,
            onRetryLoad = viewModel::load,
            onPageChanged = viewModel::goTo,
            onNext = viewModel::next,
            onPrevious = viewModel::previous,
            onKeepScreenOnChanged = viewModel::setKeepScreenOn,
            onAddNote = viewModel::openNoteSheet,
            onDismissNote = viewModel::dismissNoteSheet,
            onSaveNote = viewModel::saveNote,
            onRetryNote = viewModel::retryFailedNote,
            onDiscardFailedNote = viewModel::discardFailedNote,
            onDecreaseServings = viewModel::decreaseServings,
            onIncreaseServings = viewModel::increaseServings,
            onDismissServingsError = viewModel::dismissServingsError,
            onCook = viewModel::cook,
            onUndoCooking = viewModel::undoCooking,
            onDismissPantryMessage = viewModel::dismissPantryMessage,
        ),
    )
}

/** Keeps the display on while this composable is shown and [enabled] is true. */
@Composable
fun KeepScreenOn(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = false }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookingContent(state: CookingUiState, actions: CookingActions) {
    val snackbarHostState = remember { SnackbarHostState() }
    NoteFailureSnackbar(state.failedNote, snackbarHostState, actions)
    ServingsFailureSnackbar(state.servingsChangeFailed, snackbarHostState, actions.onDismissServingsError)
    PantrySnackbar(state.pantryMessage, snackbarHostState, actions)
    Scaffold(
        topBar = { CookingTopBar(state, actions) },
        bottomBar = { if (state.recipe != null) StepNavigationBar(state, actions) },
        floatingActionButton = { AddNoteButton(state, actions) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        val recipe = state.recipe
        when {
            recipe != null -> RecipePager(recipe, state, actions, Modifier.padding(padding))
            state.loading -> LoadingIndicator(Modifier.padding(padding))
            else -> ErrorWithRetry(stringResource(R.string.error_loading), actions.onRetryLoad, Modifier.padding(padding))
        }
    }
    state.noteStepId?.let { NoteSheet(onDismiss = actions.onDismissNote, onSave = actions.onSaveNote) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CookingTopBar(state: CookingUiState, actions: CookingActions) {
    TopAppBar(
        title = {
            Text(state.recipe?.title.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        navigationIcon = {
            IconButton(onClick = actions.onNavigateUp) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
        },
        actions = {
            Text(stringResource(R.string.keep_screen_on), style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = state.keepScreenOn,
                onCheckedChange = actions.onKeepScreenOnChanged,
                modifier = Modifier.padding(end = 8.dp).testTag(CookingTestTags.KEEP_SCREEN_ON),
            )
        },
    )
}

@Composable
private fun AddNoteButton(state: CookingUiState, actions: CookingActions) {
    val step = state.stepAt(state.currentPage) ?: return
    ExtendedFloatingActionButton(
        onClick = { actions.onAddNote(step.id) },
        icon = { Icon(Icons.Filled.EditNote, contentDescription = null) },
        text = { Text(stringResource(R.string.action_add_note)) },
    )
}

@Composable
private fun RecipePager(recipe: RecipeDto, state: CookingUiState, actions: CookingActions, modifier: Modifier) {
    val pagerState = rememberPagerState(initialPage = state.currentPage) { state.pageCount }
    SyncPagerWithState(pagerState, state.currentPage, actions.onPageChanged)
    HorizontalPager(state = pagerState, modifier = modifier.fillMaxSize()) { page ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            val step = state.stepAt(page)
            if (step == null) {
                IngredientsPage(recipe, state.stock) { ServingsSelector(recipe, state, actions) }
            } else {
                StepPage(recipe, step) {
                    if (state.pantryEnabled && page == state.lastPage) CookedButton(state.cooking, actions)
                }
            }
        }
    }
}

/** Buttons change the view model page; swiping reports the settled page back. */
@Composable
private fun SyncPagerWithState(pagerState: PagerState, currentPage: Int, onPageChanged: (Int) -> Unit) {
    LaunchedEffect(currentPage) {
        if (pagerState.currentPage != currentPage) pagerState.animateScrollToPage(currentPage)
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }.collect(onPageChanged)
    }
}

@Composable
private fun StepNavigationBar(state: CookingUiState, actions: CookingActions) {
    BottomAppBar {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(
                onClick = actions.onPrevious,
                enabled = state.canGoBack,
                modifier = Modifier.testTag(CookingTestTags.BACK),
            ) {
                Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = null)
                Text(stringResource(R.string.action_previous))
            }
            Text(positionLabel(state), modifier = Modifier.testTag(CookingTestTags.POSITION))
            TextButton(
                onClick = actions.onNext,
                enabled = state.canGoForward,
                modifier = Modifier.testTag(CookingTestTags.NEXT),
            ) {
                Text(stringResource(R.string.action_next))
                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null)
            }
        }
    }
}

@Composable
private fun positionLabel(state: CookingUiState): String =
    if (state.currentPage == CookingUiState.INGREDIENTS_PAGE) {
        stringResource(R.string.ingredients_title)
    } else {
        pluralStringResource(R.plurals.step_position, state.stepCount, state.currentPage, state.stepCount)
    }

@Composable
private fun NoteFailureSnackbar(failedNote: PendingNote?, hostState: SnackbarHostState, actions: CookingActions) {
    val message = stringResource(R.string.note_save_failed)
    val retry = stringResource(R.string.action_retry)
    LaunchedEffect(failedNote) {
        if (failedNote == null) return@LaunchedEffect
        val result = hostState.showSnackbar(message, actionLabel = retry, duration = SnackbarDuration.Indefinite)
        if (result == SnackbarResult.ActionPerformed) actions.onRetryNote() else actions.onDiscardFailedNote()
    }
}

@Composable
private fun ServingsFailureSnackbar(failed: Boolean, hostState: SnackbarHostState, onShown: () -> Unit) {
    val message = stringResource(R.string.servings_change_failed)
    LaunchedEffect(failed) {
        if (!failed) return@LaunchedEffect
        hostState.showSnackbar(message)
        onShown()
    }
}

@Composable
private fun CookedButton(cooking: Boolean, actions: CookingActions) {
    Spacer(Modifier.height(24.dp))
    Button(
        onClick = { actions.onCook(false) },
        enabled = !cooking,
        modifier = Modifier.fillMaxWidth().testTag(CookingTestTags.COOKED),
    ) {
        Icon(Icons.Filled.Check, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.action_cooked))
    }
    Text(
        stringResource(R.string.cooked_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

/** Shows the outcome of a pantry action once; "undo" and "book again" are offered as snackbar actions. */
@Composable
private fun PantrySnackbar(message: PantryMessage?, hostState: SnackbarHostState, actions: CookingActions) {
    val text = message?.let { pantryText(it) }
    val undo = stringResource(R.string.action_undo)
    val bookAgain = stringResource(R.string.action_book_again)
    LaunchedEffect(message) {
        if (message == null || text == null) return@LaunchedEffect
        val actionLabel = when (message) {
            is PantryMessage.Booked -> undo.takeIf { message.result.logId != null }
            PantryMessage.RecentlyCooked -> bookAgain
            else -> null
        }
        val result = hostState.showSnackbar(
            text,
            actionLabel = actionLabel,
            withDismissAction = actionLabel != null,
            duration = if (actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        // Dismiss first: the action may set a new message right away, which must not be cleared.
        actions.onDismissPantryMessage()
        if (result == SnackbarResult.ActionPerformed) {
            when (message) {
                is PantryMessage.Booked -> message.result.logId?.let(actions.onUndoCooking)
                PantryMessage.RecentlyCooked -> actions.onCook(true)
                else -> Unit
            }
        }
    }
}

@Composable
private fun pantryText(message: PantryMessage): String = when (message) {
    is PantryMessage.Booked -> bookedText(message.result)
    PantryMessage.RecentlyCooked -> stringResource(R.string.cooked_recently)
    PantryMessage.Undone -> stringResource(R.string.cooked_undone)
    PantryMessage.Failed -> stringResource(R.string.cooked_failed)
}

@Composable
private fun bookedText(result: CookingResultDto): String {
    val consumed = result.consumed.size
    val text = pluralStringResource(R.plurals.cooked_consumed, consumed, consumed)
    if (result.shortages.isEmpty()) return text
    return text + " " + stringResource(R.string.cooked_shortages, result.shortages.joinToString { it.productName })
}
