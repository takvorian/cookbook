package de.tiktak.cookbook.mealplan.api;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import de.tiktak.cookbook.mealplan.MealSlot;
import de.tiktak.cookbook.recipe.api.RecipeRequest;

/**
 * A weekly plan. The start of the week is part of the URL; {@code weekStart} in the
 * body is optional and, if present, must match it (the meal plan file carries it).
 */
public record MealPlanRequest(
        LocalDate weekStart,
        @NotNull LocalDate weekEnd,
        @Size(max = 30) String version,
        @NotNull List<@Valid EntryRequest> entries) {

    /**
     * A meal. Either {@code recipe} is given (cooked for this meal) or
     * {@code leftoverOf} names the meal whose leftovers are eaten.
     */
    public record EntryRequest(
            @NotNull LocalDate date,
            @NotNull MealSlot slot,
            @Positive Integer servings,
            @Valid RecipeRequest recipe,
            @Valid SlotReference leftoverOf) {
    }

    public record SlotReference(@NotNull LocalDate date, @NotNull MealSlot slot) {
    }
}
