package de.tiktak.cookbook.ui.cooking

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.tiktak.cookbook.testing.RegisterComposeHostActivityRule
import de.tiktak.cookbook.testing.TestData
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

    private fun showScreen() {
        compose.setContent {
            CookingContent(
                state = state,
                actions = CookingActions(
                    onNext = { state = state.copy(currentPage = state.currentPage + 1) },
                    onPrevious = { state = state.copy(currentPage = state.currentPage - 1) },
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
}
