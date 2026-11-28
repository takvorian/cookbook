package de.tiktak.cookbook.importing;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class SchemaOrgRecipeExtractorTest {

    private static final String URL = "https://www.chefkoch.de/rezepte/123/linsen-dal.html";

    private final SchemaOrgRecipeExtractor extractor = new SchemaOrgRecipeExtractor(JsonMapper.builder().build());

    @Test
    void readsRecipeFromJsonLd() throws IOException {
        ImportedRecipe recipe = extractor.extract(fixture("chefkoch-sample.html"), URL).orElseThrow();

        assertThat(recipe.title()).isEqualTo("Linsen-Dal mit Spinat");
        assertThat(recipe.description()).isEqualTo("Ein schnelles Dal & dazu Reis.");
        assertThat(recipe.servings()).isEqualTo(4);
        assertThat(recipe.kcal()).isEqualTo(520);
        assertThat(recipe.ingredientLines()).hasSize(5).contains("250 g rote Linsen");
        assertThat(recipe.instructions()).hasSize(1);
        assertThat(recipe.categories()).containsExactly("Hauptspeise", "Indien");
        assertThat(recipe.sourceRef()).isEqualTo(URL);
    }

    @Test
    void readsHowToStepsAndSectionsInsideGraph() {
        String html = page("""
                {"@context":"https://schema.org","@graph":[
                  {"@type":"WebPage","name":"Page"},
                  {"@type":["Recipe","Thing"],"name":"Brot","recipeYield":["1","1 Laib"],
                   "recipeIngredient":"500 g Mehl",
                   "recipeInstructions":[
                     {"@type":"HowToSection","name":"Teig","itemListElement":[
                       {"@type":"HowToStep","text":"Mehl sieben."},
                       {"@type":"HowToStep","text":"Kneten."}]},
                     {"@type":"HowToStep","text":"Backen."}]}
                ]}
                """);

        ImportedRecipe recipe = extractor.extract(html, URL).orElseThrow();

        assertThat(recipe.title()).isEqualTo("Brot");
        assertThat(recipe.servings()).isEqualTo(1);
        assertThat(recipe.ingredientLines()).containsExactly("500 g Mehl");
        assertThat(recipe.instructions()).containsExactly("Mehl sieben.", "Kneten.", "Backen.");
    }

    @Test
    void ignoresMalformedJsonAndPagesWithoutRecipe() {
        assertThat(extractor.extract(page("{ not json"), URL)).isEmpty();
        assertThat(extractor.extract(page("{\"@type\":\"Article\"}"), URL)).isEmpty();
    }

    @Test
    void createsStructuredDraftWithSingleSteps() throws IOException {
        ImportedRecipe imported = extractor.extract(fixture("chefkoch-sample.html"), URL).orElseThrow();

        var command = RecipeDraftFactory.create(imported, de.tiktak.cookbook.recipe.SourceType.URL);

        assertThat(command.content().steps()).extracting(step -> step.text()).containsExactly(
                "Zwiebeln und Knoblauch hacken.", "Mit Kurkuma anschwitzen.",
                "Die Linsen zugeben und ca. 15 Min. köcheln lassen.", "Mit Salz abschmecken.");
        assertThat(command.content().steps().get(0).ingredientPositions()).containsExactly(0, 1);
        assertThat(command.content().ingredients().get(2).name()).isEqualTo("rote Linsen");
        assertThat(command.categoryNames()).containsExactly("Hauptspeise", "Indien");
    }

    private static String page(String json) {
        return "<html><head><script type=\"application/ld+json\">" + json + "</script></head></html>";
    }

    private static String fixture(String name) throws IOException {
        try (InputStream stream = SchemaOrgRecipeExtractorTest.class.getResourceAsStream("/import/" + name)) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
