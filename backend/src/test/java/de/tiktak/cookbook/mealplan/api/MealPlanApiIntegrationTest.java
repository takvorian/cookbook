package de.tiktak.cookbook.mealplan.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import de.tiktak.cookbook.ApiTestSupport;
import tools.jackson.databind.JsonNode;

class MealPlanApiIntegrationTest extends ApiTestSupport {

    private static final String PLAN_PATH = "/api/v1/meal-plans/2026-11-28";

    private static final String PLAN = """
            {
              "weekEnd": "2026-12-04",
              "version": "v112",
              "entries": [
                {"date": "2026-11-30", "slot": "DINNER", "servings": 2, "recipe": {
                  "title": "Mung Dal mit Kartoffeln, Spinat und Ei",
                  "servings": 2,
                  "ingredients": [
                    {"quantity": 200, "unit": "g", "name": "Mung Dal Chilka", "note": "Vorrat"},
                    {"quantity": 300, "unit": "g", "name": "Kartoffeln"}
                  ],
                  "steps": [
                    {"text": "Mung Dal abgiessen und abspuelen", "ingredientPositions": [0]},
                    {"text": "Kartoffeln wuerfeln", "ingredientPositions": [1]}
                  ]}},
                {"date": "2026-12-01", "slot": "LUNCH", "servings": 1,
                 "leftoverOf": {"date": "2026-11-30", "slot": "DINNER"}},
                {"date": "2026-11-28", "slot": "DINNER", "servings": 6, "recipe": {
                  "title": "Pizza fuer sechs",
                  "steps": [{"text": "Teig ausrollen"}]}}
              ]
            }
            """;

    @Autowired
    private EntityManager entityManager;

    @Test
    void savesAWeeklyPlanWithLeftovers() throws Exception {
        putJson(PLAN_PATH, PLAN)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries", hasSize(3)))
                .andExpect(jsonPath("$.entries[0].date").value("2026-11-28"))
                .andExpect(jsonPath("$.entries[2].leftover").value(true));

        JsonNode plan = read(getJson(PLAN_PATH));
        assertThat(plan.at("/entries/2/recipeId").asLong()).isEqualTo(plan.at("/entries/1/recipeId").asLong());
        getJson("/api/v1/meal-plans").andExpect(jsonPath("$[0].version").value("v112"));
    }

    @Test
    void keepsPlanRecipesOutOfTheCollection() throws Exception {
        putJson(PLAN_PATH, PLAN);

        getJson("/api/v1/recipes").andExpect(jsonPath("$", hasSize(0)));
        getJson("/api/v1/recipes?kind=MEAL_PLAN").andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void savingAgainUpdatesInPlaceAndKeepsNotes() throws Exception {
        JsonNode first = read(putJson(PLAN_PATH, PLAN));
        long dalId = first.at("/entries/1/recipeId").asLong();
        JsonNode dal = read(getJson("/api/v1/recipes/" + dalId));
        long firstStep = dal.at("/steps/0/id").asLong();
        long secondStep = dal.at("/steps/1/id").asLong();
        postJson("/api/v1/recipes/" + dalId + "/steps/" + firstStep + "/notes", "{\"text\": \"Laenger einweichen\"}");
        postJson("/api/v1/recipes/" + dalId + "/steps/" + secondStep + "/notes", "{\"text\": \"Kleiner schneiden\"}");

        String changed = PLAN.replace("{\"quantity\": 300, \"unit\": \"g\", \"name\": \"Kartoffeln\"}",
                        "{\"quantity\": 400, \"unit\": \"g\", \"name\": \"Kartoffeln\"}")
                .replaceAll(",\\s*\\{\"text\": \"Kartoffeln wuerfeln\"[^}]*}", "");
        JsonNode second = read(putJson(PLAN_PATH, changed));

        assertThat(second.at("/entries/1/recipeId").asLong()).isEqualTo(dalId);
        JsonNode updated = read(getJson("/api/v1/recipes/" + dalId));
        assertThat(updated.at("/ingredients/1/quantity").asInt()).isEqualTo(400);
        assertThat(updated.at("/steps")).hasSize(1);
        assertThat(updated.at("/steps/0/notes/0/text").asString()).isEqualTo("Laenger einweichen");
        assertThat(updated.at("/notesWithoutStep/0/text").asString()).isEqualTo("Kleiner schneiden");
        assertThat(updated.at("/notesWithoutStep/0/stepText").asString()).isEqualTo("Kartoffeln wuerfeln");
    }

    @Test
    void savingAgainUpdatesTheDetailsOfRecipesLoadedAsProxies() throws Exception {
        long dalId = read(putJson(PLAN_PATH, PLAN)).at("/entries/1/recipeId").asLong();
        startNewPersistenceContext();

        putJson(PLAN_PATH, PLAN.replace("\"title\": \"Mung Dal mit Kartoffeln, Spinat und Ei\",\n      \"servings\": 2",
                "\"title\": \"Mung Dal mit Spinat\", \"description\": \"Mild\",\n      \"servings\": 3"))
                .andExpect(status().isOk());
        startNewPersistenceContext();

        getJson("/api/v1/recipes/" + dalId)
                .andExpect(jsonPath("$.title").value("Mung Dal mit Spinat"))
                .andExpect(jsonPath("$.description").value("Mild"))
                .andExpect(jsonPath("$.servings").value(3));
    }

    @Test
    void deletesRecipesOfMealsThatWereRemoved() throws Exception {
        JsonNode first = read(putJson(PLAN_PATH, PLAN));
        long pizzaId = first.at("/entries/0/recipeId").asLong();

        String withoutPizza = PLAN.substring(0, PLAN.indexOf(",\n    {\"date\": \"2026-11-28\""))
                + "\n  ]\n}\n";
        putJson(PLAN_PATH, withoutPizza).andExpect(jsonPath("$.entries", hasSize(2)));

        getJson("/api/v1/recipes/" + pizzaId).andExpect(status().isNotFound());
    }

    @Test
    void rejectsLeftoversOfUnknownMeals() throws Exception {
        String invalid = PLAN.replace("\"leftoverOf\": {\"date\": \"2026-11-30\"", "\"leftoverOf\": {\"date\": \"2026-11-29\"");

        putJson(PLAN_PATH, invalid).andExpect(status().isBadRequest());
    }

    @Test
    void rejectsMealsOutsideTheWeek() throws Exception {
        putJson(PLAN_PATH, PLAN.replace("\"2026-11-28\", \"slot\": \"DINNER\", \"servings\": 6",
                "\"2026-12-24\", \"slot\": \"DINNER\", \"servings\": 6")).andExpect(status().isBadRequest());
    }

    @Test
    void deletesAPlanWithItsRecipes() throws Exception {
        long dalId = read(putJson(PLAN_PATH, PLAN)).at("/entries/1/recipeId").asLong();

        deleteJson(PLAN_PATH).andExpect(status().isNoContent());

        getJson(PLAN_PATH).andExpect(status().isNotFound());
        getJson("/api/v1/recipes/" + dalId).andExpect(status().isNotFound());
    }

    @Test
    void adoptsAPlanRecipeIntoTheCollection() throws Exception {
        long dalId = read(putJson(PLAN_PATH, PLAN)).at("/entries/1/recipeId").asLong();

        postJson("/api/v1/recipes/" + dalId + "/adopt", "")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("STANDARD"));
        getJson("/api/v1/recipes").andExpect(jsonPath("$", hasSize(1)));
    }

    /** Requests share the test transaction; without this they would reuse the already loaded entities. */
    private void startNewPersistenceContext() {
        entityManager.flush();
        entityManager.clear();
    }
}
