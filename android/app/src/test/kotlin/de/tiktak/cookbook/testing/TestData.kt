package de.tiktak.cookbook.testing

import de.tiktak.cookbook.data.api.BookingDto
import de.tiktak.cookbook.data.api.CookingResultDto
import de.tiktak.cookbook.data.api.IngredientDto
import de.tiktak.cookbook.data.api.IngredientStockDto
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.NoteDto
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.StepDto
import de.tiktak.cookbook.data.api.StockStatus

object TestData {

    const val RECIPE_ID = 7L
    const val FIRST_STEP_ID = 101L
    const val SECOND_STEP_ID = 102L
    const val ORIGINAL_SERVINGS = 2

    val recipe = RecipeDto(
        id = RECIPE_ID,
        title = "Mung Dal",
        servings = ORIGINAL_SERVINGS,
        ingredients = listOf(
            IngredientDto(id = 1, position = 0, quantity = 3.0, name = "Zwiebeln"),
            IngredientDto(id = 2, position = 1, quantity = 1.0, unit = "Zehe", name = "Knoblauch"),
        ),
        steps = listOf(
            StepDto(id = FIRST_STEP_ID, position = 0, text = "{{3}} Zwiebeln hacken", ingredientPositions = listOf(0)),
            StepDto(id = SECOND_STEP_ID, position = 1, text = "{{1}} Knoblauchzehe pressen", ingredientPositions = listOf(1)),
        ),
    )

    /** [recipe] as a current server delivers it, with quantities scaled to [servings]. */
    fun scaledRecipe(servings: Int = ORIGINAL_SERVINGS): RecipeDto {
        val factor = servings.toDouble() / ORIGINAL_SERVINGS
        return recipe.copy(
            displayServings = servings,
            ingredients = recipe.ingredients.map { it.copy(displayQuantity = it.quantity?.times(factor)) },
            steps = recipe.steps.map { step ->
                val quantity = recipe.ingredientsOf(step).single().quantity!! * factor
                step.copy(displayText = step.text.replace(Regex("""\{\{.*?}}"""), formatted(quantity)))
            },
        )
    }

    fun note(stepId: Long, text: String, inputMethod: InputMethod = InputMethod.TYPED) =
        NoteDto(id = 900, stepId = stepId, text = text, inputMethod = inputMethod, createdAt = "2026-11-28T18:00:00Z")

    private fun formatted(quantity: Double): String =
        if (quantity % 1.0 == 0.0) quantity.toInt().toString() else quantity.toString()

    const val COOKING_LOG_ID = 55L

    /** Stock of the first ingredient (3 Zwiebeln) in Grocy. */
    val onionStock = IngredientStockDto(
        position = 0,
        name = "Zwiebeln",
        status = StockStatus.ENOUGH,
        productName = "Zwiebeln",
        needed = 240.0,
        inStock = 500.0,
        unit = "g",
    )

    fun cookingResult(shortages: List<BookingDto> = emptyList()) = CookingResultDto(
        logId = COOKING_LOG_ID,
        consumed = listOf(BookingDto("Zwiebeln", 240.0, "g"), BookingDto("Knoblauch", 1.0, "Zehe")),
        shortages = shortages,
    )
}
