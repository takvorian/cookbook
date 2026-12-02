package de.tiktak.cookbook.pantry;

/**
 * How an ingredient name is linked to the pantry.
 *
 * @param name        ingredient name as first written in a recipe
 * @param uses        number of recipe lines with this name
 * @param state       kind of link
 * @param productId   linked Grocy product, {@code null} if none
 * @param productName name of that product, {@code null} if none
 */
public record IngredientMappingView(String name, long uses, State state, Long productId, String productName) {

    public enum State {
        /** Neither linked nor marked as untracked: needs a decision. */
        OPEN,
        /** Linked explicitly. */
        MAPPED,
        /** Linked because a Grocy product has the same name. */
        SAME_NAME,
        /** Not kept in stock. */
        UNTRACKED
    }
}
