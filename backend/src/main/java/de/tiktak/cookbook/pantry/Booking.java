package de.tiktak.cookbook.pantry;

import java.math.BigDecimal;

/** An amount of a Grocy product in its stock unit. */
public record Booking(String productName, BigDecimal amount, String unit) {
}
