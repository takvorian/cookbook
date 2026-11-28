package de.tiktak.cookbook.mealplan;

import java.time.LocalDate;
import java.util.List;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.recipe.RecipeCommand;

/** A complete weekly plan as delivered by the meal plan workflow. */
public record MealPlanCommand(LocalDate weekStart, LocalDate weekEnd, String version, List<Entry> entries) {

    public MealPlanCommand {
        entries = entries == null ? List.of() : List.copyOf(entries);
    }

    /**
     * One meal. Exactly one of {@code recipe} (a freshly cooked meal) or
     * {@code leftoverOf} (the meal whose leftovers are eaten) is set.
     */
    public record Entry(MealSlotKey key, Integer servings, RecipeCommand recipe, MealSlotKey leftoverOf) {

        public Entry {
            if ((recipe == null) == (leftoverOf == null)) {
                throw new InvalidInputException("error.mealPlan.recipeOrLeftover", key.date(), key.slot());
            }
        }

        public boolean isLeftover() {
            return leftoverOf != null;
        }
    }
}
