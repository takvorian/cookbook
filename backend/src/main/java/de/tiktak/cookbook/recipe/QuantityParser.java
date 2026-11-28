package de.tiktak.cookbook.recipe;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses amounts such as {@code 2}, {@code 2,5}, {@code 1.5}, {@code ½},
 * {@code 1 ½}, {@code 1½} or {@code 1 1/2}.
 */
public final class QuantityParser {

    private static final int SCALE = 3;

    static final Map<Character, BigDecimal> UNICODE_FRACTIONS = Map.of(
            '½', new BigDecimal("0.5"),
            '⅓', new BigDecimal("0.333"),
            '⅔', new BigDecimal("0.667"),
            '¼', new BigDecimal("0.25"),
            '¾', new BigDecimal("0.75"),
            '⅛', new BigDecimal("0.125"));

    /**
     * A single amount: a fraction alone, or an integer or decimal optionally followed
     * by a fraction. The plain fraction comes first so that "1/2" is not read as "1".
     */
    public static final String AMOUNT_REGEX =
            "(?:\\d+/\\d+|[½⅓⅔¼¾⅛]|\\d+(?:[.,]\\d+)?(?:\\s*(?:[½⅓⅔¼¾⅛]|\\d+/\\d+))?)";

    private static final Pattern AMOUNT = Pattern.compile(
            "(?<whole>\\d+(?:[.,]\\d+)?)?\\s*(?:(?<unicode>[½⅓⅔¼¾⅛])|(?<numerator>\\d+)/(?<denominator>\\d+))?");

    private QuantityParser() {
    }

    public static Optional<BigDecimal> parse(String text) {
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String trimmed = text.strip();
        Matcher fractionOnly = Pattern.compile("(?<numerator>\\d+)/(?<denominator>\\d+)").matcher(trimmed);
        if (fractionOnly.matches()) {
            return fraction(fractionOnly.group("numerator"), fractionOnly.group("denominator"));
        }
        Matcher matcher = AMOUNT.matcher(trimmed);
        if (!matcher.matches() || trimmed.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal total = BigDecimal.ZERO;
        boolean found = false;
        if (matcher.group("whole") != null) {
            total = total.add(new BigDecimal(matcher.group("whole").replace(',', '.')));
            found = true;
        }
        if (matcher.group("unicode") != null) {
            total = total.add(UNICODE_FRACTIONS.get(matcher.group("unicode").charAt(0)));
            found = true;
        }
        if (matcher.group("numerator") != null) {
            Optional<BigDecimal> part = fraction(matcher.group("numerator"), matcher.group("denominator"));
            if (part.isEmpty()) {
                return Optional.empty();
            }
            total = total.add(part.get());
            found = true;
        }
        return found ? Optional.of(total.stripTrailingZeros()) : Optional.empty();
    }

    private static Optional<BigDecimal> fraction(String numerator, String denominator) {
        BigDecimal divisor = new BigDecimal(denominator);
        if (divisor.signum() == 0) {
            return Optional.empty();
        }
        return Optional.of(new BigDecimal(numerator).divide(divisor, SCALE, RoundingMode.HALF_UP).stripTrailingZeros());
    }
}
