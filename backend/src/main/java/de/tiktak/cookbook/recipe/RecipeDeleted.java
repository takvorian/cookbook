package de.tiktak.cookbook.recipe;

/** Published before a recipe is deleted, so that dependent data (notes) is removed first. */
public record RecipeDeleted(long recipeId) {
}
