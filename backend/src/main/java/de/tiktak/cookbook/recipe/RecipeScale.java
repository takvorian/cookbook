package de.tiktak.cookbook.recipe;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import de.tiktak.cookbook.common.InvalidInputException;

/**
 * Converts the quantities of a recipe to another number of servings.
 *
 * <p>Step texts mark amounts that grow with the number of servings as {@code {{200 g}}},
 * {@code {{½ TL}}} or {@code {{1–2}}}. Every marker is scaled on its own, so a step may use
 * only part of an ingredient. Unmarked numbers (times, temperatures, sizes) stay as they are.
 */
public final class RecipeScale {

    public static final int MAX_SERVINGS = 100;
    public static final RecipeScale ORIGINAL = new RecipeScale(null, BigDecimal.ONE);

    private static final Pattern MARKER = Pattern.compile("\\{\\{(?<content>[^{}]*)}}");
    private static final Pattern MARKED_AMOUNT = Pattern.compile(
            "(?<from>" + QuantityParser.AMOUNT_REGEX + ")"
                    + "(?:\\s*[-–]\\s*(?<to>" + QuantityParser.AMOUNT_REGEX + "))?"
                    + "\\s*(?<unit>[^\\d\\s].*)?");
    private static final Set<String> SMALL_METRIC_UNITS = Set.of("g", "ml");
    private static final Set<String> LARGE_METRIC_UNITS = Set.of("kg", "l");
    private static final BigDecimal TEN = BigDecimal.TEN;
    private static final BigDecimal HUNDRED = new BigDecimal(100);
    private static final BigDecimal THREE = new BigDecimal(3);
    private static final int KITCHEN_FRACTION_SCALE = 3;

    private final Integer servings;
    private final BigDecimal factor;

    private RecipeScale(Integer servings, BigDecimal factor) {
        this.servings = servings;
        this.factor = factor;
    }

    /**
     * @param baseServings      servings the recipe is written for; without them nothing can be converted
     * @param requestedServings wanted servings, or {@code null} for the original amounts
     */
    public static RecipeScale of(Integer baseServings, Integer requestedServings) {
        if (requestedServings != null && (requestedServings < 1 || requestedServings > MAX_SERVINGS)) {
            throw new InvalidInputException("error.recipe.invalidServings");
        }
        if (baseServings == null) {
            return ORIGINAL;
        }
        if (requestedServings == null || requestedServings.equals(baseServings)) {
            return new RecipeScale(baseServings, BigDecimal.ONE);
        }
        BigDecimal factor = new BigDecimal(requestedServings).divide(new BigDecimal(baseServings), MathContext.DECIMAL64);
        return new RecipeScale(requestedServings, factor);
    }

    /** Servings the amounts are shown for, or {@code null} if the recipe has no servings. */
    public Integer servings() {
        return servings;
    }

    public boolean isScaled() {
        return factor.compareTo(BigDecimal.ONE) != 0;
    }

    public BigDecimal quantity(BigDecimal quantity, String unit) {
        if (quantity == null || !isScaled()) {
            return quantity;
        }
        return round(quantity.multiply(factor), unit);
    }

    /** Replaces every marker with the converted amount, formatted by {@code format}. */
    public String text(String text, Function<BigDecimal, String> format) {
        if (text == null) {
            return null;
        }
        return MARKER.matcher(text).replaceAll(marker ->
                Matcher.quoteReplacement(renderMarker(marker.group("content").strip(), format)));
    }

    private String renderMarker(String content, Function<BigDecimal, String> format) {
        Matcher amount = MARKED_AMOUNT.matcher(content);
        if (!amount.matches()) {
            return content;
        }
        String unit = Optional.ofNullable(amount.group("unit")).map(String::strip).orElse("");
        Optional<BigDecimal> from = QuantityParser.parse(amount.group("from"));
        Optional<BigDecimal> to = Optional.ofNullable(amount.group("to")).flatMap(QuantityParser::parse);
        if (from.isEmpty() || (amount.group("to") != null && to.isEmpty())) {
            return content;
        }
        StringBuilder result = new StringBuilder(format.apply(quantity(from.get(), unit)));
        to.ifPresent(upper -> result.append('–').append(format.apply(quantity(upper, unit))));
        if (!unit.isEmpty()) {
            result.append(' ').append(unit);
        }
        return result.toString();
    }

    /**
     * Rounds to amounts one can measure: grams and millilitres to 0.5, 1 or 5,
     * kilograms and litres to 0.05, everything else (spoons, pieces, cans) to quarters
     * or thirds below 3 and to halves or whole numbers above. Never rounds down to zero.
     */
    static BigDecimal round(BigDecimal value, String unit) {
        String normalizedUnit = unit == null ? "" : unit.strip().toLowerCase(Locale.ROOT);
        if (SMALL_METRIC_UNITS.contains(normalizedUnit)) {
            BigDecimal step = value.compareTo(HUNDRED) >= 0 ? new BigDecimal(5)
                    : value.compareTo(TEN) >= 0 ? BigDecimal.ONE : new BigDecimal("0.5");
            return roundToStep(value, step);
        }
        if (LARGE_METRIC_UNITS.contains(normalizedUnit)) {
            return roundToStep(value, new BigDecimal("0.05"));
        }
        if (value.compareTo(TEN) >= 0) {
            return roundToStep(value, BigDecimal.ONE);
        }
        if (value.compareTo(THREE) >= 0) {
            return roundToStep(value, new BigDecimal("0.5"));
        }
        return nearestKitchenFraction(value);
    }

    private static BigDecimal roundToStep(BigDecimal value, BigDecimal step) {
        BigDecimal steps = value.divide(step, 0, RoundingMode.HALF_UP).max(BigDecimal.ONE);
        return steps.multiply(step).stripTrailingZeros();
    }

    private static BigDecimal nearestKitchenFraction(BigDecimal value) {
        return IntStream.rangeClosed(1, 12)
                .mapToObj(twelfths -> twelfths % 3 == 0 || twelfths % 4 == 0
                        ? Optional.of(new BigDecimal(twelfths).divide(new BigDecimal(12), KITCHEN_FRACTION_SCALE,
                                RoundingMode.HALF_UP))
                        : Optional.<BigDecimal>empty())
                .flatMap(Optional::stream)
                .flatMap(fraction -> IntStream.rangeClosed(0, 2).mapToObj(whole -> fraction.add(new BigDecimal(whole))))
                .min(Comparator.comparing((BigDecimal candidate) -> candidate.subtract(value).abs()))
                .map(BigDecimal::stripTrailingZeros)
                .orElse(value);
    }
}
