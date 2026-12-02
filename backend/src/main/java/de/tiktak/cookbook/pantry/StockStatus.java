package de.tiktak.cookbook.pantry;

/** How well the pantry covers one ingredient of a recipe. */
public enum StockStatus {
    /** Enough in stock. */
    ENOUGH,
    /** Some in stock, but less than needed. */
    LOW,
    /** Nothing in stock. */
    MISSING,
    /** Deliberately not kept in stock (salt, spices). */
    UNTRACKED,
    /** No Grocy product is linked to the ingredient yet. */
    UNMAPPED,
    /** Linked, but Grocy cannot convert the recipe unit into the stock unit. */
    UNCONVERTIBLE;

    /** Whether the pantry knows the stock of the ingredient. */
    public boolean isKnown() {
        return this == ENOUGH || this == LOW || this == MISSING;
    }
}
