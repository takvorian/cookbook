package de.tiktak.cookbook.importing;

import java.util.List;

import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.Nutrition;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.SourceType;
import de.tiktak.cookbook.recipe.StepData;

/** Turns raw imported text into a structured recipe with single steps. */
public final class RecipeDraftFactory {

    private RecipeDraftFactory() {
    }

    public static RecipeCommand create(ImportedRecipe imported, SourceType sourceType) {
        List<IngredientData> ingredients = imported.ingredientLines().stream()
                .map(IngredientParser::parse)
                .filter(ingredient -> !ingredient.name().isEmpty())
                .toList();
        List<String> stepTexts = imported.instructions().stream()
                .flatMap(instruction -> StepSplitter.split(instruction).stream())
                .toList();
        List<StepData> steps = IngredientMatcher.assign(ingredients, stepTexts);
        Nutrition nutrition = new Nutrition(imported.kcal(), null, null, null);
        RecipeDetails details = new RecipeDetails(imported.title(), imported.description(), imported.servings(),
                nutrition, sourceType, imported.sourceRef(),
                sourceType == SourceType.URL ? imported.sourceRef() : null);
        return new RecipeCommand(details, new RecipeContent(ingredients, steps), imported.categories(), null);
    }
}
