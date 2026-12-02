package de.tiktak.cookbook.pantry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import de.tiktak.cookbook.ApiTestSupport;

import tools.jackson.databind.JsonNode;

/**
 * Runs the pantry against a real Grocy: checks the API mapping, unit conversion,
 * consuming, undoing and the shopping list. Skipped without Docker.
 */
@Testcontainers(disabledWithoutDocker = true)
class GrocyIntegrationTest extends ApiTestSupport {

    private static final int GROCY_PORT = 80;
    private static final long FRIDGE = 2;

    @Container
    @SuppressWarnings("resource")
    static final GenericContainer<?> GROCY = new GenericContainer<>("lscr.io/linuxserver/grocy:latest")
            .withEnv("GROCY_DISABLE_AUTH", "true")
            .withExposedPorts(GROCY_PORT)
            // The first page view creates Grocy's database.
            .waitingFor(Wait.forHttp("/").forStatusCodeMatching(code -> code < 400));

    private static long carrots;
    private static long eggs;

    @DynamicPropertySource
    static void grocy(DynamicPropertyRegistry registry) {
        registry.add("cookbook.grocy.url", GrocyIntegrationTest::grocyUrl);
        registry.add("cookbook.grocy.api-key", () -> "unused-with-disabled-auth");
    }

    @BeforeAll
    static void grocyHasCarrotsAndEggs() {
        long grams = create("quantity_units", Map.of("name", "g", "name_plural", "g"));
        long pieces = create("quantity_units", Map.of("name", "Stück", "name_plural", "Stück"));
        carrots = create("products", product("Möhren", grams));
        eggs = create("products", product("Eier", pieces));
        grocy().post().uri("/stock/products/{id}/add", carrots).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("amount", 500)).retrieve().toBodilessEntity();
        grocy().post().uri("/stock/products/{id}/add", eggs).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("amount", 2)).retrieve().toBodilessEntity();
    }

    @Test
    void cooksUndoesAndFillsTheShoppingList() throws Exception {
        long recipeId = read(postJson("/api/v1/recipes", """
                {"title": "Möhren-Rührei", "servings": 2, "ingredients": [
                  {"quantity": 200, "unit": "g", "name": "Möhren"},
                  {"quantity": 3, "name": "Eier"},
                  {"quantity": 1, "unit": "TL", "name": "Salz"}]}
                """)).get("id").asLong();

        getJson("/api/v1/recipes/" + recipeId + "/availability")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("ENOUGH"))
                .andExpect(jsonPath("$[1].status").value("LOW"))
                .andExpect(jsonPath("$[2].status").value("UNMAPPED"));

        JsonNode cooked = read(postJson("/api/v1/recipes/" + recipeId + "/cooked", "{}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.consumed[0].amount").value(200))
                .andExpect(jsonPath("$.shortages[0].productName").value("Eier"))
                .andExpect(jsonPath("$.unmapped[0]").value("Salz")));
        assertThat(stockOf(carrots)).isEqualByComparingTo("300");
        assertThat(stockOf(eggs)).isEqualByComparingTo("0");

        postJson("/api/v1/recipes/" + recipeId + "/cooked", "{}").andExpect(status().isConflict());

        postJson("/api/v1/cooking-log/" + cooked.get("logId").asLong() + "/undo", "").andExpect(status().isNoContent());
        assertThat(stockOf(carrots)).isEqualByComparingTo("500");
        assertThat(stockOf(eggs)).isEqualByComparingTo("2");

        putJson("/api/v1/meal-plans/2026-11-28", """
                {"weekEnd": "2026-12-04", "entries": [
                  {"date": "2026-11-30", "slot": "DINNER", "recipe": {"title": "Rührei", "servings": 2,
                    "ingredients": [{"quantity": 4, "name": "Eier"}, {"quantity": 100, "unit": "g", "name": "Möhren"}]}},
                  {"date": "2026-12-01", "slot": "LUNCH", "leftoverOf": {"date": "2026-11-30", "slot": "DINNER"}}]}
                """).andExpect(status().isOk());
        postJson("/api/v1/meal-plans/2026-11-28/shopping-list", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.added.length()").value(1))
                .andExpect(jsonPath("$.added[0].productName").value("Eier"))
                .andExpect(jsonPath("$.added[0].amount").value(2));
        postJson("/api/v1/meal-plans/2026-11-28/shopping-list", "")
                .andExpect(jsonPath("$.added.length()").value(0));
    }

    @Test
    void showsTheStockAndBooksFromTheRecipePage() throws Exception {
        long recipeId = read(postJson("/api/v1/recipes", """
                {"title": "Möhrensalat", "servings": 2, "ingredients": [
                  {"quantity": 100, "unit": "g", "name": "Möhren"},
                  {"quantity": 1, "unit": "Prise", "name": "Salz"}]}
                """)).get("id").asLong();

        mvc.perform(get("/recipes/{id}", recipeId).with(user("cook")).locale(Locale.GERMAN))
                .andExpect(content().string(containsString("id=\"pantry\"")));
        mvc.perform(get("/recipes/{id}/pantry", recipeId).with(user("cook")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("500 g vorrätig")))
                .andExpect(content().string(containsString("keinem Grocy-Produkt zugeordnet")));

        String booked = mvc.perform(post("/recipes/{id}/cooked", recipeId).with(user("cook")).with(csrf())
                        .locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("100 g Möhren")))
                .andReturn().getResponse().getContentAsString();
        assertThat(stockOf(carrots)).isEqualByComparingTo("400");

        Matcher undo = Pattern.compile("/pantry/cooking/(\\d+)/undo").matcher(booked);
        assertThat(undo.find()).isTrue();
        mvc.perform(post("/pantry/cooking/{id}/undo", undo.group(1)).with(user("cook")).with(csrf())
                        .locale(Locale.GERMAN))
                .andExpect(content().string(containsString("rückgängig")));
        assertThat(stockOf(carrots)).isEqualByComparingTo("500");

        mvc.perform(get("/pantry").param("all", "true").with(user("cook")).locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Salz")))
                .andExpect(content().string(containsString("Produkt mit gleichem Namen")));
    }

    private static String grocyUrl() {
        return "http://" + GROCY.getHost() + ":" + GROCY.getMappedPort(GROCY_PORT);
    }

    private static RestClient grocy() {
        return RestClient.create(grocyUrl() + "/api");
    }

    private static Map<String, Object> product(String name, long unit) {
        return Map.of("name", name, "location_id", FRIDGE, "qu_id_stock", unit, "qu_id_purchase", unit,
                "qu_id_consume", unit, "qu_id_price", unit);
    }

    private static long create(String entity, Map<String, Object> fields) {
        Map<String, Object> created = grocy().post().uri("/objects/{entity}", entity)
                .contentType(MediaType.APPLICATION_JSON).body(fields).retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return Long.parseLong(String.valueOf(created.get("created_object_id")));
    }

    private static BigDecimal stockOf(long productId) {
        List<Grocy.StockEntry> stock = grocy().get().uri("/stock").retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return stock.stream().filter(entry -> entry.productId() == productId).map(Grocy.StockEntry::amount)
                .findFirst().orElse(BigDecimal.ZERO);
    }
}
