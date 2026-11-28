package de.tiktak.cookbook.testing

import de.tiktak.cookbook.data.api.IngredientDto
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.NoteDto
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.StepDto

object TestData {

    const val RECIPE_ID = 7L
    const val FIRST_STEP_ID = 101L
    const val SECOND_STEP_ID = 102L

    val recipe = RecipeDto(
        id = RECIPE_ID,
        title = "Mung Dal",
        servings = 2,
        ingredients = listOf(
            IngredientDto(id = 1, position = 0, quantity = 3.0, name = "Zwiebeln"),
            IngredientDto(id = 2, position = 1, quantity = 1.0, unit = "Zehe", name = "Knoblauch"),
        ),
        steps = listOf(
            StepDto(id = FIRST_STEP_ID, position = 0, text = "3 Zwiebeln hacken", ingredientPositions = listOf(0)),
            StepDto(id = SECOND_STEP_ID, position = 1, text = "1 Knoblauchzehe pressen", ingredientPositions = listOf(1)),
        ),
    )

    fun note(stepId: Long, text: String, inputMethod: InputMethod = InputMethod.TYPED) =
        NoteDto(id = 900, stepId = stepId, text = text, inputMethod = inputMethod, createdAt = "2026-11-28T18:00:00Z")
}
