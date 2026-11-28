package de.tiktak.cookbook.recipe;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import de.tiktak.cookbook.recipe.IngredientDifference.Change;

/** Compares the ingredients of a variant with those of its base recipe by ingredient name. */
public final class IngredientComparison {

    private IngredientComparison() {
    }

    public static List<IngredientDifference> compare(List<IngredientData> base, List<IngredientData> variant) {
        Map<String, IngredientData> remainingBase = indexByName(base);
        List<IngredientDifference> differences = new ArrayList<>();
        for (IngredientData variantIngredient : variant) {
            IngredientData baseIngredient = remainingBase.remove(key(variantIngredient));
            differences.add(differenceOf(baseIngredient, variantIngredient));
        }
        remainingBase.values().forEach(removed -> differences.add(
                new IngredientDifference(Change.REMOVED, removed, null)));
        return differences;
    }

    private static IngredientDifference differenceOf(IngredientData base, IngredientData variant) {
        if (base == null) {
            return new IngredientDifference(Change.ADDED, null, variant);
        }
        Change change = sameAmount(base, variant) ? Change.UNCHANGED : Change.CHANGED;
        return new IngredientDifference(change, base, variant);
    }

    private static boolean sameAmount(IngredientData base, IngredientData variant) {
        return sameQuantity(base.quantity(), variant.quantity())
                && Objects.equals(normalizedUnit(base), normalizedUnit(variant));
    }

    private static boolean sameQuantity(BigDecimal left, BigDecimal right) {
        if (left == null || right == null) {
            return left == right;
        }
        return left.compareTo(right) == 0;
    }

    private static String normalizedUnit(IngredientData ingredient) {
        return ingredient.unit() == null ? null : ingredient.unit().toLowerCase(Locale.ROOT);
    }

    private static Map<String, IngredientData> indexByName(List<IngredientData> ingredients) {
        Map<String, IngredientData> index = new LinkedHashMap<>();
        ingredients.forEach(ingredient -> index.putIfAbsent(key(ingredient), ingredient));
        return index;
    }

    private static String key(IngredientData ingredient) {
        return ingredient.name().toLowerCase(Locale.ROOT);
    }
}
