package de.tiktak.cookbook.recipe;

import java.util.List;

import de.tiktak.cookbook.common.InvalidInputException;

/** Ingredients and steps of a recipe. Steps refer to ingredients by position. */
public record RecipeContent(List<IngredientData> ingredients, List<StepData> steps) {

    public static final RecipeContent EMPTY = new RecipeContent(List.of(), List.of());

    public RecipeContent {
        ingredients = List.copyOf(ingredients);
        steps = List.copyOf(steps);
        validate(ingredients, steps);
    }

    private static void validate(List<IngredientData> ingredients, List<StepData> steps) {
        for (int i = 0; i < ingredients.size(); i++) {
            IngredientData ingredient = ingredients.get(i);
            if (ingredient.name().isEmpty()) {
                throw new InvalidInputException("error.recipe.ingredientNameMissing", i + 1);
            }
            if (ingredient.exceedsLengthLimits()) {
                throw new InvalidInputException("error.recipe.ingredientTooLong", i + 1);
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            StepData step = steps.get(i);
            if (step.text().isEmpty()) {
                throw new InvalidInputException("error.recipe.stepTextMissing", i + 1);
            }
            if (step.text().length() > StepData.MAX_TEXT_LENGTH) {
                throw new InvalidInputException("error.recipe.stepTooLong", i + 1);
            }
            boolean unknownIngredient = step.ingredientPositions().stream()
                    .anyMatch(position -> position < 0 || position >= ingredients.size());
            if (unknownIngredient) {
                throw new InvalidInputException("error.recipe.unknownIngredientReference", i + 1);
            }
        }
    }
}
