package de.tiktak.cookbook.recipe;

import java.util.List;

/**
 * Everything needed to create or update a recipe.
 *
 * @param categoryNames categories by name; unknown names are created
 * @param baseRecipeId  optional recipe this one is a variant of
 */
public record RecipeCommand(
        RecipeDetails details,
        RecipeContent content,
        List<String> categoryNames,
        Long baseRecipeId) {

    public RecipeCommand {
        content = content == null ? RecipeContent.EMPTY : content;
        categoryNames = categoryNames == null ? List.of() : List.copyOf(categoryNames);
    }
}
