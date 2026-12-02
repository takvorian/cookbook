package de.tiktak.cookbook.pantry;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * What Grocy knows at one moment: products, their stock and how recipe units
 * convert into each product's stock unit.
 */
final class PantryStock {

    /** Unit assumed for ingredients without a unit ("3 Zwiebeln"). */
    static final String PIECE_UNIT = "Stück";
    private static final int AMOUNT_SCALE = 2;

    private final Map<Long, Grocy.Product> products;
    private final Map<String, Grocy.Product> productsByName;
    private final Map<Long, BigDecimal> amounts;
    private final Map<Long, List<Grocy.Conversion>> conversions;

    PantryStock(List<Grocy.Product> products, List<Grocy.StockEntry> stock, List<Grocy.Conversion> conversions) {
        this.products = products.stream().collect(Collectors.toMap(Grocy.Product::id, Function.identity()));
        this.productsByName = products.stream().collect(Collectors.toMap(
                product -> IngredientNames.normalize(product.name()), Function.identity(), (first, second) -> first));
        this.amounts = stock.stream().collect(Collectors.toMap(Grocy.StockEntry::productId, Grocy.StockEntry::amount,
                BigDecimal::add));
        this.conversions = conversions.stream().filter(conversion -> conversion.productId() != null)
                .collect(Collectors.groupingBy(Grocy.Conversion::productId));
    }

    static PantryStock load(GrocyClient grocy) {
        return new PantryStock(grocy.products(), grocy.stock(), grocy.conversions());
    }

    Optional<Grocy.Product> product(long id) {
        return Optional.ofNullable(products.get(id));
    }

    /** A product whose name equals the (normalised) ingredient name; such ingredients need no mapping. */
    Optional<Grocy.Product> productNamed(String normalizedName) {
        return Optional.ofNullable(productsByName.get(normalizedName));
    }

    BigDecimal amount(long productId) {
        return amounts.getOrDefault(productId, BigDecimal.ZERO);
    }

    /** Converts a recipe amount into the product's stock unit; empty if Grocy knows no conversion. */
    Optional<BigDecimal> toStockUnit(Grocy.Product product, BigDecimal quantity, String unit) {
        String unitName = unit == null || unit.isBlank() ? PIECE_UNIT : unit.strip();
        return conversionsOf(product).stream()
                .filter(conversion -> conversion.toUnitId() == product.stockUnitId() && conversion.isFrom(unitName))
                .findFirst()
                .map(conversion -> round(quantity.multiply(conversion.factor())));
    }

    /** Name of the product's stock unit, in plural unless the amount is one. */
    String unitName(Grocy.Product product, BigDecimal amount) {
        return conversionsOf(product).stream()
                .filter(conversion -> conversion.fromUnitId() == product.stockUnitId()
                        && conversion.toUnitId() == product.stockUnitId())
                .findFirst()
                .map(identity -> BigDecimal.ONE.compareTo(amount) == 0 || identity.toUnitPluralName() == null
                        ? identity.toUnitName() : identity.toUnitPluralName())
                .orElse("");
    }

    static BigDecimal round(BigDecimal amount) {
        BigDecimal rounded = amount.setScale(AMOUNT_SCALE, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.scale() < 0 ? rounded.setScale(0) : rounded;
    }

    private List<Grocy.Conversion> conversionsOf(Grocy.Product product) {
        return conversions.getOrDefault(product.id(), List.of());
    }
}
