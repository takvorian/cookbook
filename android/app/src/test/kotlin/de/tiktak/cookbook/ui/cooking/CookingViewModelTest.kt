package de.tiktak.cookbook.ui.cooking

import app.cash.turbine.test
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
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CookingViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repository = mockk<RecipeRepository> {
        coEvery { recipe(TestData.RECIPE_ID) } returns TestData.recipe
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
}
