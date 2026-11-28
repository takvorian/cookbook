package de.tiktak.cookbook.recipe.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import de.tiktak.cookbook.note.api.NoteResponse;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.SourceType;

/** Full recipe including the notes of every step. */
public record RecipeResponse(
        long id,
        String title,
        String description,
        Integer servings,
        Integer displayServings,
        NutritionDto nutrition,
        RecipeKind kind,
        SourceType sourceType,
        String sourceRef,
        String sourceUrl,
        List<String> categories,
        RecipeReference baseRecipe,
        List<RecipeReference> variants,
        List<IngredientResponse> ingredients,
        List<StepResponse> steps,
        List<NoteResponse> notesWithoutStep,
        Instant createdAt,
        Instant updatedAt) {

    public record RecipeReference(long id, String title) {
    }

    public record IngredientResponse(long id, int position, BigDecimal quantity, BigDecimal displayQuantity,
                                     String unit, String name, String note) {
    }

    public record StepResponse(long id, int position, String text, String displayText, Integer durationMinutes,
                               Set<Integer> ingredientPositions, List<NoteResponse> notes) {
    }
}
