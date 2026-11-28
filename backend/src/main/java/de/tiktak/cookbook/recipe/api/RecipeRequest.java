package de.tiktak.cookbook.recipe.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.SourceType;
import de.tiktak.cookbook.recipe.StepData;

/** Recipe as sent by clients (Android app, Claude Code, meal plan workflow). */
public record RecipeRequest(
        @NotBlank @Size(max = RecipeDetails.MAX_TITLE_LENGTH) String title,
        @Size(max = RecipeDetails.MAX_DESCRIPTION_LENGTH) String description,
        @Positive Integer servings,
        @Valid NutritionDto nutrition,
        SourceType sourceType,
        @Size(max = RecipeDetails.MAX_SOURCE_REF_LENGTH) String sourceRef,
        @Size(max = RecipeDetails.MAX_SOURCE_URL_LENGTH) String sourceUrl,
        List<@NotBlank @Size(max = 100) String> categories,
        Long baseRecipeId,
        List<@Valid IngredientRequest> ingredients,
        List<@Valid StepRequest> steps) {

    /**
     * @param quantity optional amount; decimals use a dot
     * @param unit     optional unit, e.g. "g" or "TL"
     */
    public record IngredientRequest(
            @PositiveOrZero BigDecimal quantity,
            @Size(max = 30) String unit,
            @NotBlank @Size(max = 200) String name,
            @Size(max = 300) String note) {
    }

    /**
     * @param ingredientPositions zero-based positions in {@code ingredients} that this step uses
     */
    public record StepRequest(
            @NotBlank @Size(max = StepData.MAX_TEXT_LENGTH) String text,
            @PositiveOrZero Integer durationMinutes,
            Set<@PositiveOrZero Integer> ingredientPositions) {
    }
}
