package de.tiktak.cookbook.recipe;

import de.tiktak.cookbook.common.InvalidInputException;

/** Descriptive values of a recipe besides ingredients and steps. */
public record RecipeDetails(
        String title,
        String description,
        Integer servings,
        Nutrition nutrition,
        SourceType sourceType,
        String sourceRef) {

    public static final int MAX_TITLE_LENGTH = 200;
    public static final int MAX_DESCRIPTION_LENGTH = 4000;
    public static final int MAX_SOURCE_REF_LENGTH = 1000;

    public RecipeDetails {
        title = title == null ? "" : title.strip();
        if (title.isEmpty() || title.length() > MAX_TITLE_LENGTH) {
            throw new InvalidInputException("error.recipe.invalidTitle");
        }
        if (servings != null && servings <= 0) {
            throw new InvalidInputException("error.recipe.invalidServings");
        }
        description = description == null || description.isBlank() ? null : description.strip();
        nutrition = nutrition == null ? Nutrition.UNKNOWN : nutrition;
        sourceType = sourceType == null ? SourceType.MANUAL : sourceType;
        sourceRef = sourceRef == null || sourceRef.isBlank() ? null : sourceRef.strip();
        if ((description != null && description.length() > MAX_DESCRIPTION_LENGTH)
                || (sourceRef != null && sourceRef.length() > MAX_SOURCE_REF_LENGTH)) {
            throw new InvalidInputException("error.recipe.textTooLong");
        }
    }
}
