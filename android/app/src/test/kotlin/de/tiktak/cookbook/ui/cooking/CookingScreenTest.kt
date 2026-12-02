package de.tiktak.cookbook.ui.cooking

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.tiktak.cookbook.data.api.BookingDto
import de.tiktak.cookbook.data.api.StockStatus
import de.tiktak.cookbook.testing.RegisterComposeHostActivityRule
import de.tiktak.cookbook.testing.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.rules.RuleChain
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.TARGET_SDK], qualifiers = "en")
class CookingScreenTest {

    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(RegisterComposeHostActivityRule()).around(compose)

    private var state by mutableStateOf(CookingUiState(loading = false, recipe = TestData.recipe))

    private val cookCalls = mutableListOf<Boolean>()
    private val undoCalls = mutableListOf<Long>()

    private fun showScreen() {
        compose.setContent {
            CookingContent(
                state = state,
                actions = CookingActions(
                    onNext = { state = state.copy(currentPage = state.currentPage + 1) },
                    onPrevious = { state = state.copy(currentPage = state.currentPage - 1) },
                    onIncreaseServings = { state = state.copy(servings = state.servings!! + 1) },
                    onDecreaseServings = { state = state.copy(servings = state.servings!! - 1) },
                    onCook = { force -> cookCalls += force },
                    onUndoCooking = { undoCalls += it },
                    onDismissPantryMessage = { state = state.copy(pantryMessage = null) },
                ),
            )
        }
    }

    @Test
    fun `starts with the ingredient overview`() {
        showScreen()

        compose.onNodeWithTag(CookingTestTags.POSITION).assertTextEquals("Ingredients")
        compose.onNodeWithTag(CookingTestTags.BACK).assertIsNotEnabled()
        compose.onNodeWithText("3 Zwiebeln").assertExists()
    }

    @Test
    fun `next and back move through the steps`() {
        showScreen()

        compose.onNodeWithTag(CookingTestTags.NEXT).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(CookingTestTags.POSITION).assertTextEquals("Step 1 of 2")
        compose.onNodeWithText("3 Zwiebeln hacken").assertExists()

        compose.onNodeWithTag(CookingTestTags.NEXT).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(CookingTestTags.POSITION).assertTextEquals("Step 2 of 2")
        compose.onNodeWithTag(CookingTestTags.NEXT).assertIsNotEnabled()

        compose.onNodeWithTag(CookingTestTags.BACK).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag(CookingTestTags.POSITION).assertTextEquals("Step 1 of 2")
        compose.onNodeWithTag(CookingTestTags.NEXT).assertIsEnabled()
    }

    @Test
    fun `shows the servings selector with scaled quantities and a hint`() {
        state = CookingUiState(loading = false, recipe = TestData.scaledRecipe(servings = 4), servings = 4)
        showScreen()

        compose.onNodeWithTag(CookingTestTags.SERVINGS_VALUE).assertTextEquals("4 servings")
        compose.onNodeWithTag(CookingTestTags.SERVINGS_HINT).assertTextEquals("Converted from 2 servings")
        compose.onNodeWithText("6 Zwiebeln").assertExists()

        compose.onNodeWithContentDescription("More servings").performClick()
        compose.onNodeWithTag(CookingTestTags.SERVINGS_VALUE).assertTextEquals("5 servings")
        compose.onNodeWithContentDescription("Fewer servings").assertIsEnabled()
    }

    @Test
    fun `step pages show the scaled display text`() {
        state = CookingUiState(loading = false, recipe = TestData.scaledRecipe(servings = 4), servings = 4)
        showScreen()

        compose.onNodeWithTag(CookingTestTags.NEXT).performClick()
        compose.waitForIdle()

        compose.onNodeWithText("6 Zwiebeln hacken").assertExists()
    }

    @Test
    fun `no selector without display servings`() {
        showScreen()

        compose.onNodeWithTag(CookingTestTags.SERVINGS_VALUE).assertDoesNotExist()
        compose.onNodeWithText("2 servings").assertExists()
    }

    @Test
    fun `decrease is disabled at one serving and no hint for original servings`() {
        val recipe = TestData.scaledRecipe(servings = 1).copy(servings = 1)
        state = CookingUiState(loading = false, recipe = recipe, servings = 1)
        showScreen()

        compose.onNodeWithTag(CookingTestTags.SERVINGS_DECREASE).assertIsNotEnabled()
        compose.onNodeWithTag(CookingTestTags.SERVINGS_HINT).assertDoesNotExist()
    }

    @Test
    fun `shows the stock of known ingredients only`() {
        val untracked = TestData.onionStock.copy(position = 1, name = "Knoblauch", status = StockStatus.UNTRACKED)
        state = state.copy(pantryEnabled = true, stock = mapOf(0 to TestData.onionStock, 1 to untracked))
        showScreen()

        compose.onNodeWithTag(CookingTestTags.stock(0)).assertExists()
        compose.onNodeWithText("In stock: 500 g").assertExists()
        compose.onNodeWithTag(CookingTestTags.stock(1)).assertDoesNotExist()
    }

    @Test
    fun `the last step offers the cooked button only with a pantry`() {
        state = state.copy(currentPage = 2)
        showScreen()
        compose.onNodeWithTag(CookingTestTags.COOKED).assertDoesNotExist()

        state = state.copy(pantryEnabled = true)
        compose.waitForIdle()
        compose.onNodeWithTag(CookingTestTags.COOKED).performScrollTo().performClick()

        assertEquals(listOf(false), cookCalls)
    }

    @Test
    fun `the cooked button is not on earlier steps`() {
        state = state.copy(currentPage = 1, pantryEnabled = true)
        showScreen()

        compose.onNodeWithTag(CookingTestTags.COOKED).assertDoesNotExist()
    }

    @Test
    fun `a booking can be undone from the snackbar`() {
        showScreen()
        val shortage = BookingDto("Möhren", 70.0, "g")
        state = state.copy(pantryMessage = PantryMessage.Booked(TestData.cookingResult(listOf(shortage))))

        compose.onNodeWithText("2 ingredients taken from the pantry. Not enough in stock: Möhren.").assertExists()
        compose.onNodeWithText("Undo").performClick()
        compose.waitForIdle()

        assertEquals(listOf(TestData.COOKING_LOG_ID), undoCalls)
        assertNull(state.pantryMessage)
    }

    @Test
    fun `a recent booking can be booked again from the snackbar`() {
        showScreen()
        state = state.copy(pantryMessage = PantryMessage.RecentlyCooked)

        compose.onNodeWithText("Book again").performClick()
        compose.waitForIdle()

        assertEquals(listOf(true), cookCalls)
    }
}
