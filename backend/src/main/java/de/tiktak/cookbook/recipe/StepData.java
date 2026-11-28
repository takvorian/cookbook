package de.tiktak.cookbook.recipe;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * Plain step values.
 *
 * @param text                the instruction, e.g. "3 Zwiebeln hacken"
 * @param durationMinutes     optional duration of the step
 * @param ingredientPositions zero-based positions of the ingredients used in this step
 */
public record StepData(String text, Integer durationMinutes, Set<Integer> ingredientPositions) {

    public static final int MAX_TEXT_LENGTH = 2000;

    public StepData {
        text = text == null ? "" : text.strip();
        ingredientPositions = ingredientPositions == null ? Set.of() : Collections.unmodifiableSortedSet(new TreeSet<>(ingredientPositions));
    }

    public static StepData of(String text) {
        return new StepData(text, null, Set.of());
    }
}
