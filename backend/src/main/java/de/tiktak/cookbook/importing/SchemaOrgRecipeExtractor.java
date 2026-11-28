package de.tiktak.cookbook.importing;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the schema.org {@code Recipe} that most recipe sites (e.g. Chefkoch)
 * embed as JSON-LD.
 */
@Component
public class SchemaOrgRecipeExtractor {

    private static final String RECIPE_TYPE = "Recipe";
    private static final Pattern FIRST_NUMBER = Pattern.compile("(\\d+)");

    private final JsonMapper jsonMapper;

    public SchemaOrgRecipeExtractor(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public Optional<ImportedRecipe> extract(String html, String sourceUrl) {
        Document document = Jsoup.parse(html, sourceUrl);
        return document.select("script[type=application/ld+json]").stream()
                .map(Element::data)
                .map(this::readJson)
                .flatMap(Optional::stream)
                .map(SchemaOrgRecipeExtractor::findRecipeNode)
                .flatMap(Optional::stream)
                .findFirst()
                .map(node -> toRecipe(node, sourceUrl));
    }

    private Optional<JsonNode> readJson(String json) {
        try {
            return Optional.of(jsonMapper.readTree(json));
        } catch (JacksonException malformed) {
            return Optional.empty();
        }
    }

    private static Optional<JsonNode> findRecipeNode(JsonNode node) {
        if (node.isArray()) {
            return elements(node).stream().map(SchemaOrgRecipeExtractor::findRecipeNode)
                    .flatMap(Optional::stream).findFirst();
        }
        if (!node.isObject()) {
            return Optional.empty();
        }
        if (isRecipe(node.path("@type"))) {
            return Optional.of(node);
        }
        return findRecipeNode(node.path("@graph"));
    }

    private static boolean isRecipe(JsonNode type) {
        if (type.isArray()) {
            return elements(type).stream().anyMatch(SchemaOrgRecipeExtractor::isRecipe);
        }
        return type.isString() && RECIPE_TYPE.equals(type.asString());
    }

    private static ImportedRecipe toRecipe(JsonNode node, String sourceUrl) {
        return new ImportedRecipe(
                text(node.path("name")),
                emptyToNull(text(node.path("description"))),
                firstNumber(node.path("recipeYield")).orElse(null),
                firstNumber(node.path("nutrition").path("calories")).orElse(null),
                strings(node.path("recipeIngredient")),
                instructions(node.path("recipeInstructions")),
                categories(node),
                sourceUrl);
    }

    private static List<String> instructions(JsonNode node) {
        List<String> result = new ArrayList<>();
        collectInstructions(node, result);
        return result;
    }

    private static void collectInstructions(JsonNode node, List<String> result) {
        if (node.isString()) {
            addIfPresent(result, cleanText(node.asString()));
        } else if (node.isArray()) {
            elements(node).forEach(element -> collectInstructions(element, result));
        } else if (node.isObject()) {
            if (node.has("itemListElement")) {
                collectInstructions(node.path("itemListElement"), result);
            } else {
                addIfPresent(result, text(node.path("text")));
            }
        }
    }

    private static List<String> categories(JsonNode node) {
        List<String> result = new ArrayList<>(strings(node.path("recipeCategory")));
        result.addAll(strings(node.path("recipeCuisine")));
        return result.stream().distinct().toList();
    }

    private static List<String> strings(JsonNode node) {
        if (node.isArray()) {
            return elements(node).stream().map(SchemaOrgRecipeExtractor::text).filter(s -> !s.isEmpty()).toList();
        }
        String single = text(node);
        return single.isEmpty() ? List.of() : List.of(single);
    }

    private static Optional<Integer> firstNumber(JsonNode node) {
        if (node.isNumber()) {
            return Optional.of(node.asInt());
        }
        String value = node.isArray() && !node.isEmpty() ? text(node.get(0)) : text(node);
        Matcher matcher = FIRST_NUMBER.matcher(value);
        return matcher.find() ? Optional.of(Integer.parseInt(matcher.group(1))) : Optional.empty();
    }

    private static String text(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) {
            return "";
        }
        if (node.isString() || node.isNumber()) {
            return cleanText(node.asString());
        }
        return "";
    }

    /** Decodes HTML entities and removes markup that some sites put into JSON-LD strings. */
    private static String cleanText(String raw) {
        String withLineBreaks = raw.replaceAll("(?i)<br\\s*/?>", "\n");
        return withLineBreaks.lines()
                .map(line -> Jsoup.parse(line).text().strip())
                .filter(line -> !line.isEmpty())
                .reduce((left, right) -> left + "\n" + right)
                .orElse("");
    }

    private static List<JsonNode> elements(JsonNode node) {
        return StreamSupport.stream(node.spliterator(), false).toList();
    }

    private static void addIfPresent(List<String> list, String value) {
        if (!value.isEmpty()) {
            list.add(value);
        }
    }

    private static String emptyToNull(String value) {
        return value.isEmpty() ? null : value;
    }
}
