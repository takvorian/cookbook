package de.tiktak.cookbook.importing;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.QuantityParser;

/**
 * Splits free-text ingredient lines such as "½ TL Kurkuma" or
 * "200 g Mung Dal (Vorrat)" into quantity, unit, name and note.
 */
public final class IngredientParser {

    private static final Set<String> UNITS = Set.of(
            "g", "kg", "mg", "ml", "l", "cl", "dl", "el", "tl", "msp", "prise", "prisen", "pck", "päckchen",
            "pkt", "packung", "dose", "dosen", "bund", "zehe", "zehen", "scheibe", "scheiben", "becher",
            "tasse", "tassen", "stück", "stk", "glas", "gläser", "handvoll", "tropfen", "blatt", "blätter",
            "zweig", "zweige", "stiel", "stiele", "stange", "stangen", "cm", "würfel", "beutel", "schuss",
            "spritzer", "kopf", "knolle", "knollen", "tbsp", "tsp", "cup", "cups", "oz", "lb", "pinch", "clove", "cloves");

    private static final Pattern LEADING_AMOUNT = Pattern.compile(
            "^(?<amount>" + QuantityParser.AMOUNT_REGEX + ")"
                    + "(?:\\s*[-–]\\s*(?<upper>" + QuantityParser.AMOUNT_REGEX + "))?"
                    + "\\s*(?<rest>.*)$");

    private static final Pattern TRAILING_PARENTHESES = Pattern.compile("^(?<text>.*?)\\s+\\((?<note>[^()]*)\\)\\s*$");

    private static final Pattern BULLET = Pattern.compile("^[-•*·▪]+\\s*");

    private IngredientParser() {
    }

    public static List<IngredientData> parseLines(String text) {
        if (text == null) {
            return List.of();
        }
        return text.lines()
                .map(String::strip)
                .filter(line -> !line.isEmpty())
                .map(IngredientParser::parse)
                .filter(ingredient -> !ingredient.name().isEmpty())
                .collect(Collectors.toList());
    }

    public static IngredientData parse(String line) {
        String text = normalizeWhitespace(BULLET.matcher(line.strip()).replaceFirst(""));
        String note = null;
        Matcher parentheses = TRAILING_PARENTHESES.matcher(text);
        if (parentheses.matches() && !parentheses.group("text").isBlank()) {
            text = parentheses.group("text");
            note = parentheses.group("note").strip();
        }

        Matcher amount = LEADING_AMOUNT.matcher(text);
        if (!amount.matches()) {
            return new IngredientData(null, null, text, note);
        }
        BigDecimal quantity = null;
        if (amount.group("upper") == null) {
            quantity = QuantityParser.parse(amount.group("amount")).orElse(null);
        } else {
            note = joinNotes(amount.group("amount") + "–" + amount.group("upper"), note);
        }
        UnitAndName unitAndName = splitUnit(amount.group("rest"));
        return new IngredientData(quantity, unitAndName.unit(), unitAndName.name(), note);
    }

    private static UnitAndName splitUnit(String rest) {
        String[] parts = rest.split("\\s+", 2);
        String candidate = parts[0];
        if (isUnit(candidate) && parts.length == 2) {
            return new UnitAndName(candidate, parts[1].strip());
        }
        return new UnitAndName(null, rest.strip());
    }

    static boolean isUnit(String token) {
        String normalized = token.toLowerCase(Locale.GERMAN);
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return UNITS.contains(normalized);
    }

    private static String joinNotes(String first, String second) {
        return Optional.ofNullable(second).filter(s -> !s.isBlank()).map(s -> first + ", " + s).orElse(first);
    }

    private static String normalizeWhitespace(String text) {
        return text.replace(' ', ' ').replaceAll("\\s+", " ").strip();
    }

    private record UnitAndName(String unit, String name) {
    }
}
