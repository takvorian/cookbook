package de.tiktak.cookbook.pantry;

import java.util.Locale;

/** Ingredient names are matched case-insensitively and with collapsed whitespace. */
final class IngredientNames {

    private IngredientNames() {
    }

    static String normalize(String name) {
        return name == null ? "" : name.strip().replaceAll("\\s+", " ").toLowerCase(Locale.GERMAN);
    }
}
