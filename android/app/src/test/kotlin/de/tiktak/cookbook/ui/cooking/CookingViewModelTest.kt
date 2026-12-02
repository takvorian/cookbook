package de.tiktak.cookbook.ui.cooking

import app.cash.turbine.test
import de.tiktak.cookbook.data.CookOutcome
import de.tiktak.cookbook.data.RecipeRepository
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.settings.Settings
import de.tiktak.cookbook.testing.FakeSettingsRepository
import de.tiktak.cookbook.testing.MainDispatcherRule
import de.tiktak.cookbook.testing.TestData
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CookingViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = mockk<RecipeRepository> {
        coEvery { recipe(TestData.RECIPE_ID) } returns TestData.recipe
        coEvery { availability(TestData.RECIPE_ID, any()) } returns null
    }
    private val settings = FakeSettingsRepository(Settings(keepScreenOn = false))

    private fun viewModel() = CookingViewModel(TestData.RECIPE_ID, repository, settings)

    @Test
    fun `loads the recipe and starts on the ingredient page`() {
        val state = viewModel().state.value

        assertFalse(state.loading)
        assertEquals(TestData.recipe, state.recipe)
        assertEquals(CookingUiState.INGREDIENTS_PAGE, state.currentPage)
        assertEquals(TestData.recipe.steps.size + 1, state.pageCount)
    }

    @Test
    fun `reports a failed load and recovers on retry`() {
        coEvery { repository.recipe(TestData.RECIPE_ID) } throws IOException("offline")
        val viewModel = viewModel()
        assertTrue(viewModel.state.value.loadFailed)

        coEvery { repository.recipe(TestData.RECIPE_ID) } returns TestData.recipe
        viewModel.load()

        assertFalse(viewModel.state.value.loadFailed)
        assertEquals(TestData.recipe, viewModel.state.value.recipe)
    }

    @Test
    fun `next and previous stay within the pages`() {
        val viewModel = viewModel()

        viewModel.previous()
        assertEquals(0, viewModel.state.value.currentPage)
        assertFalse(viewModel.state.value.canGoBack)

        repeat(times = 5) { viewModel.next() }
        assertEquals(viewModel.state.value.lastPage, viewModel.state.value.currentPage)
        assertFalse(viewModel.state.value.canGoForward)

        viewModel.previous()
        assertEquals(1, viewModel.state.value.currentPage)
        assertEquals(TestData.FIRST_STEP_ID, viewModel.state.value.stepAt(1)?.id)
    }

    @Test
    fun `goTo clamps pages reported by the pager`() {
        val viewModel = viewModel()

        viewModel.goTo(page = 99)

        assertEquals(viewModel.state.value.lastPage, viewModel.state.value.currentPage)
    }

    @Test
    fun `keep screen on follows and updates the settings`() = runTest {
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.keepScreenOn)

        viewModel.setKeepScreenOn(true)

        assertTrue(viewModel.state.value.keepScreenOn)
        assertTrue(settings.settings.value.keepScreenOn)
    }

    @Test
    fun `saving a dictated note adds it to the step and closes the sheet`() = runTest {
        val saved = TestData.note(TestData.FIRST_STEP_ID, "Mehr Kreuzkümmel", InputMethod.VOICE)
        coEvery { repository.addNote(any(), any(), any(), any()) } returns saved
        val viewModel = viewModel()

        viewModel.state.test {
            skipItems(1)
            viewModel.openNoteSheet(TestData.FIRST_STEP_ID)
            assertEquals(TestData.FIRST_STEP_ID, awaitItem().noteStepId)

            viewModel.saveNote("  Mehr Kreuzkümmel ", dictated = true)

            val after = expectMostRecentItem()
            assertNull(after.noteStepId)
            assertFalse(after.savingNote)
            assertEquals(listOf(saved), after.recipe?.steps?.first()?.notes)
        }
        coVerify {
            repository.addNote(TestData.RECIPE_ID, TestData.FIRST_STEP_ID, "Mehr Kreuzkümmel", InputMethod.VOICE)
        }
    }

    @Test
    fun `a failed note can be retried`() {
        coEvery { repository.addNote(any(), any(), any(), any()) } throws IOException("offline")
        val viewModel = viewModel()
        viewModel.openNoteSheet(TestData.SECOND_STEP_ID)

        viewModel.saveNote("Weniger Salz", dictated = false)

        val failed = viewModel.state.value.failedNote
        assertEquals(PendingNote(TestData.SECOND_STEP_ID, "Weniger Salz", InputMethod.TYPED), failed)

        val saved = TestData.note(TestData.SECOND_STEP_ID, "Weniger Salz")
        coEvery { repository.addNote(any(), any(), any(), any()) } returns saved
        viewModel.retryFailedNote()

        assertNull(viewModel.state.value.failedNote)
        assertEquals(listOf(saved), viewModel.state.value.recipe?.steps?.last()?.notes)
    }

    @Test
    fun `blank notes are not sent`() {
        val viewModel = viewModel()
        viewModel.openNoteSheet(TestData.FIRST_STEP_ID)

        viewModel.saveNote("   ", dictated = false)

        coVerify(exactly = 0) { repository.addNote(any(), any(), any(), any()) }
        assertEquals(TestData.FIRST_STEP_ID, viewModel.state.value.noteStepId)
    }

    @Test
    fun `starts with the original servings of a scalable recipe`() {
        givenScalableRecipe()

        val state = viewModel().state.value

        assertEquals(TestData.ORIGINAL_SERVINGS, state.servings)
        coVerify(exactly = 1) { repository.recipe(TestData.RECIPE_ID, null) }
    }

    @Test
    fun `rapid servings changes are debounced into one request and keep the page`() {
        givenScalableRecipe()
        val viewModel = viewModel()
        viewModel.goTo(page = 2)

        repeat(times = 3) { viewModel.increaseServings() }
        assertEquals(5, viewModel.state.value.servings)
        scheduler.advanceTimeBy(CookingViewModel.SERVINGS_DEBOUNCE_MILLIS - 1)
        coVerify(exactly = 0) { repository.recipe(TestData.RECIPE_ID, 5) }

        scheduler.advanceUntilIdle()

        coVerify(exactly = 1) { repository.recipe(TestData.RECIPE_ID, 5) }
        coVerify(exactly = 0) { repository.recipe(TestData.RECIPE_ID, 3) }
        coVerify(exactly = 0) { repository.recipe(TestData.RECIPE_ID, 4) }
        val state = viewModel.state.value
        assertEquals(5, state.servings)
        assertEquals(2, state.currentPage)
        assertEquals(7.5, state.recipe?.ingredients?.first()?.shownQuantity)
    }

    @Test
    fun `servings stay within 1 and 100`() {
        coEvery { repository.recipe(TestData.RECIPE_ID, any()) } answers {
            TestData.scaledRecipe(secondArg<Int?>() ?: CookingUiState.MIN_SERVINGS)
        }
        val viewModel = viewModel()
        assertFalse(viewModel.state.value.canDecreaseServings)

        viewModel.decreaseServings()
        scheduler.advanceUntilIdle()
        assertEquals(CookingUiState.MIN_SERVINGS, viewModel.state.value.servings)

        repeat(times = CookingUiState.MAX_SERVINGS + 5) { viewModel.increaseServings() }
        scheduler.advanceUntilIdle()

        assertEquals(CookingUiState.MAX_SERVINGS, viewModel.state.value.servings)
        assertFalse(viewModel.state.value.canIncreaseServings)
        coVerify(exactly = 1) { repository.recipe(TestData.RECIPE_ID, CookingUiState.MAX_SERVINGS) }
        coVerify(exactly = 2) { repository.recipe(TestData.RECIPE_ID, any()) }
    }

    @Test
    fun `a recipe without display servings cannot be scaled`() {
        val viewModel = viewModel()

        viewModel.increaseServings()
        scheduler.advanceUntilIdle()

        assertNull(viewModel.state.value.servings)
        coVerify(exactly = 1) { repository.recipe(TestData.RECIPE_ID, any()) }
    }

    @Test
    fun `notes stay visible when the recipe is reloaded with other servings`() {
        givenScalableRecipe()
        val saved = TestData.note(TestData.FIRST_STEP_ID, "Feiner hacken")
        coEvery { repository.addNote(any(), any(), any(), any()) } returns saved
        val viewModel = viewModel()
        viewModel.openNoteSheet(TestData.FIRST_STEP_ID)
        viewModel.saveNote("Feiner hacken", dictated = false)

        viewModel.increaseServings()
        scheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(3, state.recipe?.displayServings)
        assertEquals(listOf(saved), state.recipe?.steps?.first()?.notes)
    }

    @Test
    fun `a failed servings change keeps the recipe and resets the selector`() {
        givenScalableRecipe()
        val viewModel = viewModel()
        coEvery { repository.recipe(TestData.RECIPE_ID, 3) } throws IOException("offline")

        viewModel.increaseServings()
        scheduler.advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.servingsChangeFailed)
        assertFalse(state.loadFailed)
        assertEquals(TestData.ORIGINAL_SERVINGS, state.servings)
        assertEquals(TestData.scaledRecipe(), state.recipe)

        viewModel.dismissServingsError()
        assertFalse(viewModel.state.value.servingsChangeFailed)
    }

    private val scheduler get() = mainDispatcher.dispatcher.scheduler

    private fun givenScalableRecipe() {
        coEvery { repository.recipe(TestData.RECIPE_ID, any()) } answers {
            TestData.scaledRecipe(secondArg<Int?>() ?: TestData.ORIGINAL_SERVINGS)
        }
    }

    @Test
    fun `without a pantry no stock is shown`() {
        val state = viewModel().state.value

        assertFalse(state.pantryEnabled)
        assertTrue(state.stock.isEmpty())
    }

    @Test
    fun `loads the stock per ingredient position for the shown servings`() {
        coEvery { repository.availability(TestData.RECIPE_ID, null) } returns listOf(TestData.onionStock)

        val state = viewModel().state.value

        assertTrue(state.pantryEnabled)
        assertEquals(TestData.onionStock, state.stock[0])
    }

    @Test
    fun `a failing pantry keeps the recipe usable`() {
        coEvery { repository.availability(TestData.RECIPE_ID, any()) } throws IOException("grocy down")

        val state = viewModel().state.value

        assertFalse(state.loadFailed)
        assertEquals(TestData.recipe, state.recipe)
        assertFalse(state.pantryEnabled)
    }

    @Test
    fun `cooking books the stock, reports it and reloads the stock`() {
        coEvery { repository.availability(TestData.RECIPE_ID, null) } returns listOf(TestData.onionStock)
        val result = TestData.cookingResult()
        coEvery { repository.cook(TestData.RECIPE_ID, null, force = false) } returns CookOutcome.Booked(result)
        val viewModel = viewModel()

        viewModel.cook()

        val state = viewModel.state.value
        assertEquals(PantryMessage.Booked(result), state.pantryMessage)
        assertFalse(state.cooking)
        coVerify(exactly = 2) { repository.availability(TestData.RECIPE_ID, null) }

        viewModel.dismissPantryMessage()
        assertNull(viewModel.state.value.pantryMessage)
    }

    @Test
    fun `a recent booking asks for confirmation and force books again`() {
        coEvery { repository.cook(TestData.RECIPE_ID, null, force = false) } returns CookOutcome.RecentlyCooked
        coEvery { repository.cook(TestData.RECIPE_ID, null, force = true) } returns
            CookOutcome.Booked(TestData.cookingResult())
        val viewModel = viewModel()

        viewModel.cook()
        assertEquals(PantryMessage.RecentlyCooked, viewModel.state.value.pantryMessage)

        viewModel.cook(force = true)
        assertTrue(viewModel.state.value.pantryMessage is PantryMessage.Booked)
    }

    @Test
    fun `cooking uses the chosen servings`() {
        givenScalableRecipe()
        coEvery { repository.cook(TestData.RECIPE_ID, 3, force = false) } returns
            CookOutcome.Booked(TestData.cookingResult())
        val viewModel = viewModel()
        viewModel.increaseServings()
        scheduler.advanceUntilIdle()

        viewModel.cook()

        coVerify { repository.cook(TestData.RECIPE_ID, 3, force = false) }
    }

    @Test
    fun `a failed booking is reported`() {
        coEvery { repository.cook(TestData.RECIPE_ID, any(), any()) } throws IOException("offline")
        val viewModel = viewModel()

        viewModel.cook()

        assertEquals(PantryMessage.Failed, viewModel.state.value.pantryMessage)
        assertFalse(viewModel.state.value.cooking)
    }

    @Test
    fun `undo reverts the booking`() {
        coEvery { repository.undoCooking(TestData.COOKING_LOG_ID) } returns Unit
        val viewModel = viewModel()

        viewModel.undoCooking(TestData.COOKING_LOG_ID)

        assertEquals(PantryMessage.Undone, viewModel.state.value.pantryMessage)
        coVerify { repository.undoCooking(TestData.COOKING_LOG_ID) }
    }
}
