package de.tiktak.cookbook.recipe.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import de.tiktak.cookbook.ApiTestSupport;
import tools.jackson.databind.JsonNode;

class RecipeApiIntegrationTest extends ApiTestSupport {

    static final String DAL = """
            {
              "title": "Mung Dal",
              "servings": 2,
              "nutrition": {"kcal": 520},
              "categories": ["Indisch", "Schnellkochtopf"],
              "ingredients": [
                {"quantity": 200, "unit": "g", "name": "Mung Dal", "note": "Vorrat"},
                {"quantity": 0.5, "unit": "TL", "name": "Kurkuma"},
                {"quantity": 3, "name": "Zwiebeln"}
              ],
              "steps": [
                {"text": "3 Zwiebeln hacken", "ingredientPositions": [2]},
                {"text": "Dal mit Kurkuma 4 Minuten garen", "durationMinutes": 4, "ingredientPositions": [0, 1]}
              ]
            }
            """;

    @Test
    void rejectsCallsWithoutValidApiKey() throws Exception {
        mvc.perform(get("/api/v1/recipes").header(HttpHeaders.ACCEPT_LANGUAGE, "de"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(containsString("API-Key")));
        mvc.perform(get("/api/v1/recipes").header("X-Api-Key", "wrong")).andExpect(status().isUnauthorized());
    }

    @Test
    void createsReadsUpdatesAndDeletesARecipe() throws Exception {
        long id = create(DAL);

        getJson("/api/v1/recipes/" + id)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Mung Dal"))
                .andExpect(jsonPath("$.kind").value("STANDARD"))
                .andExpect(jsonPath("$.categories", hasSize(2)))
                .andExpect(jsonPath("$.ingredients[1].quantity").value(0.5))
                .andExpect(jsonPath("$.steps[1].durationMinutes").value(4))
                .andExpect(jsonPath("$.steps[1].ingredientPositions[0]").value(0));

        putJson("/api/v1/recipes/" + id, DAL.replace("\"servings\": 2", "\"servings\": 4"))
                .andExpect(jsonPath("$.servings").value(4));

        putJson("/api/v1/recipes/" + id, DAL.replace("\"servings\": 2",
                "\"servings\": 2, \"sourceType\": \"PDF\", \"sourceRef\": \"dal.pdf\", "
                        + "\"sourceUrl\": \"https://shibaskitchen.de/mung-dal/\""))
                .andExpect(jsonPath("$.sourceRef").value("dal.pdf"))
                .andExpect(jsonPath("$.sourceUrl").value("https://shibaskitchen.de/mung-dal/"));
        putJson("/api/v1/recipes/" + id, DAL.replace("\"servings\": 2", "\"servings\": 2, \"sourceUrl\": \"javascript:x\""))
                .andExpect(status().isBadRequest());

        deleteJson("/api/v1/recipes/" + id).andExpect(status().isNoContent());
        getJson("/api/v1/recipes/" + id).andExpect(status().isNotFound());
    }

    @Test
    void convertsAmountsToRequestedServings() throws Exception {
        long id = create(DAL.replace("\"3 Zwiebeln hacken\"", "\"{{3}} Zwiebeln und {{½ TL}} Kurkuma, 9 Minuten\""));

        getJson("/api/v1/recipes/" + id)
                .andExpect(jsonPath("$.servings").value(2))
                .andExpect(jsonPath("$.displayServings").value(2))
                .andExpect(jsonPath("$.ingredients[0].displayQuantity").value(200))
                .andExpect(jsonPath("$.steps[0].text").value("{{3}} Zwiebeln und {{½ TL}} Kurkuma, 9 Minuten"))
                .andExpect(jsonPath("$.steps[0].displayText").value("3 Zwiebeln und ½ TL Kurkuma, 9 Minuten"));
        getJson("/api/v1/recipes/" + id + "?servings=4")
                .andExpect(jsonPath("$.servings").value(2))
                .andExpect(jsonPath("$.displayServings").value(4))
                .andExpect(jsonPath("$.ingredients[0].quantity").value(200))
                .andExpect(jsonPath("$.ingredients[0].displayQuantity").value(400))
                .andExpect(jsonPath("$.ingredients[1].displayQuantity").value(1))
                .andExpect(jsonPath("$.steps[0].displayText").value("6 Zwiebeln und 1 TL Kurkuma, 9 Minuten"));
        getJson("/api/v1/recipes/" + id + "?servings=0").andExpect(status().isBadRequest());
    }

    @Test
    void reportsValidationErrorsAsProblemDetails() throws Exception {
        postJson("/api/v1/recipes", "{\"title\": \"\", \"ingredients\": [{\"name\": \"\"}]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.violations[*].field").value(hasItems(
                        "title", "ingredients[0].name")));
        postJson("/api/v1/recipes", "{ broken").andExpect(status().isBadRequest());
    }

    @Test
    void rejectsStepsReferringToMissingIngredientsInTheRequestLanguage() throws Exception {
        mvc.perform(authorized(post("/api/v1/recipes"))
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "de")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Reis\", \"steps\": [{\"text\": \"Kochen\", \"ingredientPositions\": [0]}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Schritt 1 verweist auf eine Zutat, die es nicht gibt."));
    }

    @Test
    void storesNotesPerStep() throws Exception {
        long id = create(DAL);
        long stepId = read(getJson("/api/v1/recipes/" + id)).at("/steps/0/id").asLong();

        postJson("/api/v1/recipes/" + id + "/steps/" + stepId + "/notes",
                "{\"text\": \"Lieber 4 Zwiebeln\", \"inputMethod\": \"VOICE\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stepText").value("3 Zwiebeln hacken"));

        JsonNode recipe = read(getJson("/api/v1/recipes/" + id));
        assertThat(recipe.at("/steps/0/notes/0/text").asString()).isEqualTo("Lieber 4 Zwiebeln");
        assertThat(recipe.at("/steps/0/notes/0/inputMethod").asString()).isEqualTo("VOICE");

        long noteId = recipe.at("/steps/0/notes/0/id").asLong();
        deleteJson("/api/v1/notes/" + noteId).andExpect(status().isNoContent());
        getJson("/api/v1/recipes/" + id + "/notes").andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void rejectsNotesForStepsOfOtherRecipes() throws Exception {
        long first = create(DAL);
        long second = create(DAL);
        long stepOfSecond = read(getJson("/api/v1/recipes/" + second)).at("/steps/0/id").asLong();

        postJson("/api/v1/recipes/" + first + "/steps/" + stepOfSecond + "/notes", "{\"text\": \"x\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void derivesVariantsAndComparesIngredients() throws Exception {
        long base = create(DAL);

        JsonNode variant = read(mvc.perform(authorized(
                        post(
                                "/api/v1/recipes/" + base + "/variants"))
                .header(HttpHeaders.ACCEPT_LANGUAGE, "de")));

        assertThat(variant.at("/title").asString()).isEqualTo("Mung Dal (Variante)");
        assertThat(variant.at("/baseRecipe/id").asLong()).isEqualTo(base);
        assertThat(variant.at("/ingredients")).hasSize(3);
        getJson("/api/v1/recipes/" + base).andExpect(jsonPath("$.variants[0].id").value(variant.at("/id").asLong()));
    }

    @Test
    void searchesByTitleIngredientAndCategory() throws Exception {
        create(DAL);
        create(DAL.replace("Mung Dal\",", "Kartoffelsuppe\",").replace("Indisch", "Suppe"));

        getJson("/api/v1/recipes?q=kurkuma").andExpect(jsonPath("$", hasSize(2)));
        getJson("/api/v1/recipes?q=suppe").andExpect(jsonPath("$[0].title").value("Kartoffelsuppe"));
        long soupCategory = read(getJson("/api/v1/categories")).findValues("name").stream()
                .filter(name -> name.asString().equals("Suppe")).count();
        assertThat(soupCategory).isEqualTo(1);
    }

    long create(String body) throws Exception {
        return read(postJson("/api/v1/recipes", body).andExpect(status().isCreated())).at("/id").asLong();
    }
}
