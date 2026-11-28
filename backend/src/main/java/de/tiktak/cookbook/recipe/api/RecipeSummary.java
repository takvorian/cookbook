package de.tiktak.cookbook.recipe.api;

import java.util.List;

import de.tiktak.cookbook.recipe.RecipeKind;

/** Short form of a recipe for lists. */
public record RecipeSummary(long id, String title, RecipeKind kind, Integer servings, Integer kcal,
                            List<String> categories, int stepCount) {
}
