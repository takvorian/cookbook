package de.tiktak.cookbook.pantry;

import java.math.BigDecimal;

/**
 * Stock of one recipe ingredient.
 *
 * @param position    position of the ingredient in the recipe
 * @param name        ingredient name as written in the recipe
 * @param status      how well the stock covers it
 * @param productName linked Grocy product, {@code null} if none
 * @param needed      amount this ingredient needs in the stock unit, {@code null} if unknown
 * @param inStock     amount in stock, {@code null} if the stock is not known
 * @param unit        stock unit of the product, {@code null} if none
 */
public record IngredientStock(int position, String name, StockStatus status, String productName,
                              BigDecimal needed, BigDecimal inStock, String unit) {
}
