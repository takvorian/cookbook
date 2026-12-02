package de.tiktak.cookbook.pantry;

import java.util.List;

/**
 * Outcome of filling the Grocy shopping list for a meal plan.
 *
 * @param added         amounts put on the shopping list
 * @param unmapped      ingredients without a Grocy product, to be bought by hand
 * @param unconvertible ingredients whose unit Grocy cannot convert
 */
public record ShoppingListResult(List<Booking> added, List<String> unmapped, List<String> unconvertible) {
}
