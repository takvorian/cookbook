package de.tiktak.cookbook.recipe;

import java.util.Set;

/**
 * Published before steps of a recipe are deleted, so that dependent data (notes)
 * can let go of them within the same transaction.
 */
public record RecipeStepsRemoved(long recipeId, Set<Long> stepIds) {
}
