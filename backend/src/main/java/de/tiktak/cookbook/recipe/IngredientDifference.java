package de.tiktak.cookbook.recipe;

/**
 * How an ingredient of a variant differs from its base recipe.
 *
 * @param base    the ingredient in the base recipe, {@code null} if it was added
 * @param variant the ingredient in the variant, {@code null} if it was removed
 */
public record IngredientDifference(Change change, IngredientData base, IngredientData variant) {

    public enum Change {
        UNCHANGED,
        CHANGED,
        ADDED,
        REMOVED
    }

    public String name() {
        return variant != null ? variant.name() : base.name();
    }
}
