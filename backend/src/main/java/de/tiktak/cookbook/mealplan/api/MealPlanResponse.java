package de.tiktak.cookbook.mealplan.api;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import de.tiktak.cookbook.mealplan.MealPlan;
import de.tiktak.cookbook.mealplan.MealPlanEntry;
import de.tiktak.cookbook.mealplan.MealSlot;

public record MealPlanResponse(LocalDate weekStart, LocalDate weekEnd, String version, Instant updatedAt,
                               List<EntryResponse> entries) {

    public record EntryResponse(LocalDate date, MealSlot slot, Integer servings, boolean leftover, long recipeId,
                                String recipeTitle, Integer kcal, int stepCount) {

        static EntryResponse of(MealPlanEntry entry) {
            var recipe = entry.getRecipe();
            return new EntryResponse(entry.getDate(), entry.getSlot(), entry.getServings(), entry.isLeftover(),
                    recipe.getId(), recipe.getTitle(), recipe.getNutrition().kcal(), recipe.getSteps().size());
        }
    }

    public static MealPlanResponse of(MealPlan plan) {
        return new MealPlanResponse(plan.getWeekStart(), plan.getWeekEnd(), plan.getVersion(), plan.getUpdatedAt(),
                plan.getEntries().stream().map(EntryResponse::of).toList());
    }
}
