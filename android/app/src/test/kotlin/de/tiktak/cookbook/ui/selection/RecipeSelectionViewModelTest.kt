package de.tiktak.cookbook.ui.selection

import de.tiktak.cookbook.data.RecipeRepository
import de.tiktak.cookbook.data.api.RecipeSummaryDto
import de.tiktak.cookbook.testing.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecipeSelectionViewModelTest {

    @get:Rule
    val mainDispatcher = MainDispatcherRule(StandardTestDispatcher())

    private val dal = RecipeSummaryDto(id = 1, title = "Mung Dal")
    private val repository = mockk<RecipeRepository> {
        coEvery { currentMealPlan() } returns null
        coEvery { searchRecipes(any()) } returns listOf(dal)
    }

    @Test
    fun `a missing meal plan is loaded as empty, not as failure`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = RecipeSelectionViewModel(repository)
        advanceUntilIdle()

        assertEquals(LoadState.Loaded(null), viewModel.state.value.week)
        assertEquals(LoadState.Loaded(listOf(dal)), viewModel.state.value.recipes)
    }

    @Test
    fun `server errors are shown as failure`() = runTest(mainDispatcher.dispatcher) {
        coEvery { repository.currentMealPlan() } throws IOException("offline")

        val viewModel = RecipeSelectionViewModel(repository)
        advanceUntilIdle()

        assertEquals(LoadState.Failed, viewModel.state.value.week)
    }

    @Test
    fun `typing searches once after a pause`() = runTest(mainDispatcher.dispatcher) {
        val viewModel = RecipeSelectionViewModel(repository)
        advanceUntilIdle()

        viewModel.changeQuery("Da")
        advanceTimeBy(DEBOUNCE_LESS_THAN_PAUSE)
        viewModel.changeQuery("Dal")
        advanceUntilIdle()

        coVerify(exactly = 0) { repository.searchRecipes("Da") }
        coVerify(exactly = 1) { repository.searchRecipes("Dal") }
    }

    private companion object {
        const val DEBOUNCE_LESS_THAN_PAUSE = 100L
    }
}
