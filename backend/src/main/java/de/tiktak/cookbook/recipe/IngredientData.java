package de.tiktak.cookbook.recipe;

import java.math.BigDecimal;

/**
 * Plain ingredient values, used to create or update ingredients.
 *
 * @param quantity optional amount, e.g. {@code 0.5}
 * @param unit     optional unit, e.g. {@code TL}
 * @param name     what is used, e.g. {@code Kurkuma}
 * @param note     optional remark, e.g. {@code Vorrat}
 */
public record IngredientData(BigDecimal quantity, String unit, String name, String note) {

    public static final int MAX_NAME_LENGTH = 200;
    public static final int MAX_UNIT_LENGTH = 30;
    public static final int MAX_NOTE_LENGTH = 300;

    public boolean exceedsLengthLimits() {
        return name.length() > MAX_NAME_LENGTH
                || (unit != null && unit.length() > MAX_UNIT_LENGTH)
                || (note != null && note.length() > MAX_NOTE_LENGTH);
    }

    public IngredientData {
        unit = blankToNull(unit);
        note = blankToNull(note);
        name = name == null ? "" : name.strip();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
