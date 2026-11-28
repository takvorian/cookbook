package de.tiktak.cookbook.common.web;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.Map;

import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import de.tiktak.cookbook.recipe.RecipeScale;

/**
 * Locale-aware display helpers for templates, available as {@code @format}.
 * Common kitchen fractions are shown as ½, ¼, ¾, ⅓ and ⅔.
 */
@Component("format")
public class DisplayFormatter {

    private static final int MAX_FRACTION_DIGITS = 2;
    private static final BigDecimal TOLERANCE = new BigDecimal("0.01");
    private static final Map<BigDecimal, String> FRACTIONS = Map.of(
            new BigDecimal("0.5"), "½",
            new BigDecimal("0.25"), "¼",
            new BigDecimal("0.75"), "¾",
            new BigDecimal("0.333"), "⅓",
            new BigDecimal("0.667"), "⅔");

    private final ZoneId zone;

    public DisplayFormatter() {
        this(ZoneId.systemDefault());
    }

    DisplayFormatter(ZoneId zone) {
        this.zone = zone;
    }

    /** For reading: "1½", "250", "0,2". */
    public String quantity(BigDecimal quantity) {
        if (quantity == null) {
            return "";
        }
        BigDecimal whole = quantity.setScale(0, RoundingMode.DOWN);
        String fraction = fractionSymbol(quantity.subtract(whole));
        if (fraction != null) {
            return whole.signum() == 0 ? fraction : whole.toPlainString() + fraction;
        }
        return decimal(quantity);
    }

    /** Step text with the amounts of {@code scale}; markers like {{200 g}} become "200 g". */
    public String stepText(RecipeScale scale, String text) {
        return scale.text(text, this::quantity);
    }

    /** Step text with the original amounts. */
    public String stepText(String text) {
        return stepText(RecipeScale.ORIGINAL, text);
    }

    /** For form fields: plain localised decimal that the parser accepts again. */
    public String formatForInput(BigDecimal quantity) {
        return quantity == null ? null : decimal(quantity);
    }

    public String dateTime(Instant instant) {
        if (instant == null) {
            return "";
        }
        return DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale()).withZone(zone).format(instant);
    }

    private static String fractionSymbol(BigDecimal remainder) {
        return FRACTIONS.entrySet().stream()
                .filter(entry -> remainder.subtract(entry.getKey()).abs().compareTo(TOLERANCE) <= 0)
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }

    private static String decimal(BigDecimal value) {
        NumberFormat format = NumberFormat.getNumberInstance(locale());
        format.setMaximumFractionDigits(MAX_FRACTION_DIGITS);
        format.setGroupingUsed(false);
        return format.format(value);
    }

    private static Locale locale() {
        return LocaleContextHolder.getLocale();
    }
}
