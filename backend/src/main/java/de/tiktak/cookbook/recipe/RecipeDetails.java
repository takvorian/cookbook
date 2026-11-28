package de.tiktak.cookbook.recipe;

import java.util.Locale;

import de.tiktak.cookbook.common.InvalidInputException;

/**
 * Descriptive values of a recipe besides ingredients and steps.
 *
 * @param sourceRef where the recipe was imported from, e.g. a file name
 * @param sourceUrl web page the recipe originally comes from; only http and https are allowed
 */
public record RecipeDetails(
        String title,
        String description,
        Integer servings,
        Nutrition nutrition,
        SourceType sourceType,
        String sourceRef,
        String sourceUrl) {

    public static final int MAX_TITLE_LENGTH = 200;
    public static final int MAX_DESCRIPTION_LENGTH = 4000;
    public static final int MAX_SOURCE_REF_LENGTH = 1000;
    public static final int MAX_SOURCE_URL_LENGTH = 1000;

    public RecipeDetails {
        title = title == null ? "" : title.strip();
        if (title.isEmpty() || title.length() > MAX_TITLE_LENGTH) {
            throw new InvalidInputException("error.recipe.invalidTitle");
        }
        if (servings != null && servings <= 0) {
            throw new InvalidInputException("error.recipe.invalidServings");
        }
        description = blankToNull(description);
        nutrition = nutrition == null ? Nutrition.UNKNOWN : nutrition;
        sourceType = sourceType == null ? SourceType.MANUAL : sourceType;
        sourceRef = blankToNull(sourceRef);
        if ((description != null && description.length() > MAX_DESCRIPTION_LENGTH)
                || (sourceRef != null && sourceRef.length() > MAX_SOURCE_REF_LENGTH)) {
            throw new InvalidInputException("error.recipe.textTooLong");
        }
        sourceUrl = blankToNull(sourceUrl);
        if (sourceUrl != null && !isWebUrl(sourceUrl)) {
            throw new InvalidInputException("error.recipe.invalidSourceUrl");
        }
    }

    /** True for an absolute http or https URL without whitespace that fits into the database column. */
    public static boolean isWebUrl(String value) {
        String lower = value.toLowerCase(Locale.ROOT);
        return value.length() <= MAX_SOURCE_URL_LENGTH
                && (lower.startsWith("https://") || lower.startsWith("http://"))
                && value.chars().noneMatch(Character::isWhitespace);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
