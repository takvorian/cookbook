package de.tiktak.cookbook.mealplan;

import java.time.LocalDate;
import java.util.Comparator;

/** Identifies a meal within a plan: date plus slot. */
public record MealSlotKey(LocalDate date, MealSlot slot) implements Comparable<MealSlotKey> {

    private static final Comparator<MealSlotKey> ORDER =
            Comparator.comparing(MealSlotKey::date).thenComparing(MealSlotKey::slot);

    @Override
    public int compareTo(MealSlotKey other) {
        return ORDER.compare(this, other);
    }
}
