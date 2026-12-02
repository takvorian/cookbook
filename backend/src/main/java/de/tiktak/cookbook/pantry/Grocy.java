package de.tiktak.cookbook.pantry;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** The parts of Grocy's REST API objects the cookbook needs. */
public final class Grocy {

    private Grocy() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Product(long id, String name, @JsonProperty("qu_id_stock") long stockUnitId) {
    }

    /** One entry of {@code quantity_unit_conversions_resolved}: Grocy lists every reachable unit pair per product. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Conversion(@JsonProperty("product_id") Long productId,
                      @JsonProperty("from_qu_id") long fromUnitId,
                      @JsonProperty("from_qu_name") String fromUnitName,
                      @JsonProperty("from_qu_name_plural") String fromUnitPluralName,
                      @JsonProperty("to_qu_id") long toUnitId,
                      @JsonProperty("to_qu_name") String toUnitName,
                      @JsonProperty("to_qu_name_plural") String toUnitPluralName,
                      BigDecimal factor) {

        boolean isFrom(String unitName) {
            return unitName.equalsIgnoreCase(fromUnitName) || unitName.equalsIgnoreCase(fromUnitPluralName);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StockEntry(@JsonProperty("product_id") long productId, BigDecimal amount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ShoppingListItem(@JsonProperty("product_id") Long productId, BigDecimal amount,
                            @JsonProperty("shopping_list_id") long listId, int done) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record StockLogEntry(@JsonProperty("transaction_id") String transactionId) {
    }
}
