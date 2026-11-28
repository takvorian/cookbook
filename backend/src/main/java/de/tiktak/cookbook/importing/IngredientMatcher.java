package de.tiktak.cookbook.importing;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.IntStream;

import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.StepData;

/**
 * Guesses which ingredients a step uses by looking for the ingredient names in
 * the step text. Word stems tolerate simple plural forms ("Zwiebeln" / "Zwiebel").
 */
public final class IngredientMatcher {

    private static final int MIN_WORD_LENGTH = 4;
    private static final int STEM_TOLERANCE = 2;

    private IngredientMatcher() {
    }

    public static List<StepData> assign(List<IngredientData> ingredients, List<String> stepTexts) {
        return stepTexts.stream()
                .map(text -> new StepData(text, null, matching(ingredients, text)))
                .toList();
    }

    static Set<Integer> matching(List<IngredientData> ingredients, String stepText) {
        String haystack = stepText.toLowerCase(Locale.GERMAN);
        Set<Integer> positions = new TreeSet<>();
        IntStream.range(0, ingredients.size())
                .filter(position -> mentions(haystack, ingredients.get(position).name()))
                .forEach(positions::add);
        return positions;
    }

    private static boolean mentions(String haystack, String ingredientName) {
        return Arrays.stream(ingredientName.toLowerCase(Locale.GERMAN).split("[^\\p{L}]+"))
                .filter(word -> word.length() >= MIN_WORD_LENGTH)
                .map(IngredientMatcher::stem)
                .anyMatch(haystack::contains);
    }

    private static String stem(String word) {
        int length = Math.max(MIN_WORD_LENGTH, word.length() - STEM_TOLERANCE);
        return word.substring(0, Math.min(length, word.length()));
    }
}
