package de.tiktak.cookbook.data.api

import kotlinx.serialization.Serializable

/*
 * Data transfer objects of the cookbook REST API (/api/v1). Field names match the
 * backend records; unknown fields are ignored so the backend can evolve.
 */

@Serializable
enum class MealSlot { BREAKFAST, LUNCH, SNACK, DINNER }

@Serializable
enum class InputMethod { TYPED, VOICE }

@Serializable
data class NutritionDto(
    val kcal: Int? = null,
    val proteinGrams: Double? = null,
    val carbsGrams: Double? = null,
    val fatGrams: Double? = null,
)

@Serializable
data class RecipeSummaryDto(
    val id: Long,
    val title: String,
    val servings: Int? = null,
    val kcal: Int? = null,
    val categories: List<String> = emptyList(),
    val stepCount: Int = 0,
)

@Serializable
data class RecipeDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    val servings: Int? = null,
    val nutrition: NutritionDto? = null,
    val categories: List<String> = emptyList(),
    val ingredients: List<IngredientDto> = emptyList(),
    val steps: List<StepDto> = emptyList(),
) {
    /** Ingredients a step uses, resolved from its ingredient positions. */
    fun ingredientsOf(step: StepDto): List<IngredientDto> =
        step.ingredientPositions.mapNotNull { position -> ingredients.getOrNull(position) }

    fun withNote(note: NoteDto): RecipeDto = copy(
        steps = steps.map { step -> if (step.id == note.stepId) step.copy(notes = step.notes + note) else step },
    )
}

@Serializable
data class IngredientDto(
    val id: Long,
    val position: Int,
    val quantity: Double? = null,
    val unit: String? = null,
    val name: String,
    val note: String? = null,
)

@Serializable
data class StepDto(
    val id: Long,
    val position: Int,
    val text: String,
    val durationMinutes: Int? = null,
    val ingredientPositions: List<Int> = emptyList(),
    val notes: List<NoteDto> = emptyList(),
)

@Serializable
data class NoteDto(
    val id: Long,
    val stepId: Long? = null,
    val text: String,
    val inputMethod: InputMethod = InputMethod.TYPED,
    val createdAt: String,
)

@Serializable
data class NoteRequestDto(
    val text: String,
    val inputMethod: InputMethod,
)

@Serializable
data class MealPlanDto(
    val weekStart: String,
    val weekEnd: String,
    val version: String? = null,
    val entries: List<MealPlanEntryDto> = emptyList(),
)

@Serializable
data class MealPlanEntryDto(
    val date: String,
    val slot: MealSlot,
    val servings: Int? = null,
    val leftover: Boolean = false,
    val recipeId: Long,
    val recipeTitle: String,
    val kcal: Int? = null,
    val stepCount: Int = 0,
)
