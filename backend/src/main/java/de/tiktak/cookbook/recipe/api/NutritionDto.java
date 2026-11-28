package de.tiktak.cookbook.recipe.api;

import java.math.BigDecimal;

import jakarta.validation.constraints.PositiveOrZero;

import de.tiktak.cookbook.recipe.Nutrition;

/** Nutritional values per serving. */
public record NutritionDto(
        @PositiveOrZero Integer kcal,
        @PositiveOrZero BigDecimal proteinGrams,
        @PositiveOrZero BigDecimal carbsGrams,
        @PositiveOrZero BigDecimal fatGrams) {

    static NutritionDto of(Nutrition nutrition) {
        return nutrition.isUnknown() ? null
                : new NutritionDto(nutrition.kcal(), nutrition.proteinGrams(), nutrition.carbsGrams(), nutrition.fatGrams());
    }

    Nutrition toNutrition() {
        return new Nutrition(kcal, proteinGrams, carbsGrams, fatGrams);
    }
}
