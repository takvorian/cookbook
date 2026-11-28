package de.tiktak.cookbook.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.StepData;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class WebIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    RecipeService recipes;

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/recipes")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void showsLoginPageInTheBrowserLanguage() throws Exception {
        mvc.perform(get("/login").locale(Locale.GERMAN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Anmelden")));
        mvc.perform(get("/login").header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(content().string(containsString("Log in")));
    }

    @Test
    void remembersAnExplicitLanguageChoice() throws Exception {
        mvc.perform(get("/login").param("lang", "en").locale(Locale.GERMAN))
                .andExpect(cookie().value("cookbook-lang", "en"))
                .andExpect(content().string(containsString("Log in")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/recipes", "/recipes/new", "/import", "/categories", "/meal-plans", "/android"})
    void rendersPages(String path) throws Exception {
        mvc.perform(asUser(get(path))).andExpect(status().isOk());
    }

    @Test
    void rendersRecipeDetailAndEditor() throws Exception {
        Recipe recipe = sampleRecipe();

        mvc.perform(asUser(get("/recipes/" + recipe.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Zwiebeln hacken")))
                .andExpect(content().string(containsString("½")));
        mvc.perform(asUser(get("/recipes/" + recipe.getId() + "/edit")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"0,5\"")));
    }

    @Test
    void searchFindsRecipesByIngredient() throws Exception {
        sampleRecipe();

        mvc.perform(asUser(get("/recipes").param("q", "kurkuma")))
                .andExpect(content().string(containsString("Testdal")));
        mvc.perform(asUser(get("/recipes").param("q", "schokolade")))
                .andExpect(content().string(containsString("Keine Rezepte gefunden")));
    }

    @Test
    void editorCommandsReturnTheChangedEditor() throws Exception {
        String html = mvc.perform(asUser(post("/recipes").with(csrf()))
                        .param("title", "Neu")
                        .param("ingredients[0].name", "Reis")
                        .param("command", "addIngredient"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("name=\"ingredients[1].name\"").contains("value=\"Reis\"");
    }

    @Test
    void savesARecipeFromTheEditor() throws Exception {
        mvc.perform(asUser(post("/recipes").with(csrf()))
                        .param("title", "Reis")
                        .param("categories", "Beilage")
                        .param("ingredients[0].quantity", "1,5")
                        .param("ingredients[0].unit", "Tassen")
                        .param("ingredients[0].name", "Basmati")
                        .param("steps[0].text", "Reis waschen")
                        .param("steps[0].ingredientPositions", "0"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/recipes/*"));

        Recipe saved = recipes.search(RecipeKind.STANDARD, null, "Reis").getFirst();
        assertThat(saved.getIngredients().getFirst().getQuantity()).isEqualByComparingTo("1.5");
        assertThat(saved.getSteps().getFirst().getIngredientPositions()).containsExactly(0);
    }

    @Test
    void showsFieldErrorsInsteadOfSaving() throws Exception {
        mvc.perform(asUser(post("/recipes").with(csrf()))
                        .param("title", "")
                        .param("ingredients[0].quantity", "viel")
                        .param("ingredients[0].name", "Salz"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bitte prüfe die markierten Felder")))
                .andExpect(content().string(containsString("Keine gültige Menge")));
    }

    @Test
    void showsBusinessErrorsAsLocalisedPage() throws Exception {
        mvc.perform(asUser(get("/recipes/999999")))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Rezept 999999 gibt es nicht")));
    }

    @Test
    void convertsTheAmountsToOtherServings() throws Exception {
        Recipe recipe = sampleRecipe();

        mvc.perform(asUser(get("/recipes/" + recipe.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("3 Zwiebeln hacken")))
                .andExpect(content().string(not(containsString("{{"))));
        mvc.perform(asUser(get("/recipes/" + recipe.getId()).param("servings", "3")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("3 Portionen")))
                .andExpect(content().string(containsString("umgerechnet von 2 Portionen")))
                .andExpect(content().string(containsString("¾ TL")))
                .andExpect(content().string(containsString("4½ Zwiebeln hacken")));
        mvc.perform(asUser(get("/recipes/" + recipe.getId()).param("servings", "500")))
                .andExpect(content().string(containsString("100 Portionen")));
    }

    private Recipe sampleRecipe() {
        RecipeContent content = new RecipeContent(
                List.of(new IngredientData(new java.math.BigDecimal("0.5"), "TL", "Kurkuma", null),
                        new IngredientData(new java.math.BigDecimal("3"), null, "Zwiebeln", null)),
                List.of(new StepData("{{3}} Zwiebeln hacken", null, java.util.Set.of(1))));
        return recipes.create(RecipeKind.STANDARD, new RecipeCommand(
                new RecipeDetails("Testdal", null, 2, null, null, null, null), content, List.of("Indisch"), null));
    }

    private static MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
        return request.with(user("cook")).locale(Locale.GERMAN);
    }
}
