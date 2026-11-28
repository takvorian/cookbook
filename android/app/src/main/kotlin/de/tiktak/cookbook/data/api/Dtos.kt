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
    /** Servings the quantities are scaled to; `null` when the recipe cannot be scaled (or on older servers). */
    val displayServings: Int? = null,
    val nutrition: NutritionDto? = null,
    val categories: List<String> = emptyList(),
    val ingredients: List<IngredientDto> = emptyList(),
    val steps: List<StepDto> = emptyList(),
) {
    /** True when the quantities shown differ from the original servings. */
    val isScaled: Boolean get() = displayServings != null && servings != null && displayServings != servings

    /** Ingredients a step uses, resolved from its ingredient positions. */
    fun ingredientsOf(step: StepDto): List<IngredientDto> =
        step.ingredientPositions.mapNotNull { position -> ingredients.getOrNull(position) }

    fun withNote(note: NoteDto): RecipeDto = copy(
        steps = steps.map { step -> if (step.id == note.stepId) step.copy(notes = step.notes + note) else step },
    )

    /** Adds notes of [previous] that this freshly loaded recipe does not contain yet, so none disappear. */
    fun withNotesKeptFrom(previous: RecipeDto?): RecipeDto {
        if (previous == null) return this
        val previousNotes = previous.steps.associate { it.id to it.notes }
        return copy(
            steps = steps.map { step ->
                val missing = previousNotes[step.id].orEmpty().filter { old -> step.notes.none { it.id == old.id } }
                if (missing.isEmpty()) step else step.copy(notes = step.notes + missing)
            },
        )
    }
}

@Serializable
data class IngredientDto(
    val id: Long,
    val position: Int,
    val quantity: Double? = null,
    /** Quantity scaled to the display servings; missing on older servers. */
    val displayQuantity: Double? = null,
    val unit: String? = null,
    val name: String,
    val note: String? = null,
) {
    /** The quantity to show: the scaled one if the server sent it, otherwise the original. */
    val shownQuantity: Double? get() = displayQuantity ?: quantity
}

@Serializable
data class StepDto(
    val id: Long,
    val position: Int,
    /** Raw text with quantity markers such as `{{200 g}}`; never shown as is. */
    val text: String,
    /** Text with scaled, localized quantities; missing on older servers. */
    val displayText: String? = null,
    val durationMinutes: Int? = null,
    val ingredientPositions: List<Int> = emptyList(),
    val notes: List<NoteDto> = emptyList(),
) {
    /** The text to show: the server's display text, otherwise the raw text without markers. */
    val shownText: String get() = displayText ?: stripQuantityMarkers(text)

    companion object {
        /** Closing braces are escaped too: Android's ICU regex engine rejects a bare `}` that the JVM accepts. */
        private val QUANTITY_MARKER = Regex("""\{\{(.*?)\}\}""")

        fun stripQuantityMarkers(text: String): String = text.replace(QUANTITY_MARKER, "$1")
    }
}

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
