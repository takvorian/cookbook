package de.tiktak.cookbook.importing;

import java.util.List;

/** Raw recipe data as found in a source, before it is parsed into ingredients and steps. */
public record ImportedRecipe(
        String title,
        String description,
        Integer servings,
        Integer kcal,
        List<String> ingredientLines,
        List<String> instructions,
        List<String> categories,
        String sourceRef) {

    public ImportedRecipe {
        ingredientLines = List.copyOf(ingredientLines);
        instructions = List.copyOf(instructions);
        categories = List.copyOf(categories);
    }
}
