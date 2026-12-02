package de.tiktak.cookbook.pantry;

import java.util.List;

/**
 * Outcome of booking a recipe as cooked.
 *
 * @param logId         entry to undo the booking with, {@code null} if nothing was consumed
 * @param consumed      amounts taken from the stock
 * @param shortages     amounts that were needed but not in stock
 * @param unmapped      ingredients without a Grocy product
 * @param unconvertible ingredients whose unit Grocy cannot convert
 */
public record CookingResult(Long logId, List<Booking> consumed, List<Booking> shortages, List<String> unmapped,
                            List<String> unconvertible) {
}
