package de.tiktak.cookbook.importing.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import de.tiktak.cookbook.ApiTestSupport;
import de.tiktak.cookbook.importing.HtmlFetcher;
import tools.jackson.databind.JsonNode;

class ImportApiIntegrationTest extends ApiTestSupport {

    @MockitoBean
    HtmlFetcher fetcher;

    @Test
    void importsARecipeFromAWebPage() throws Exception {
        given(fetcher.fetch(anyString())).willReturn(fixture());

        JsonNode summary = read(postJson("/api/v1/imports/url",
                "{\"url\": \"https://www.chefkoch.de/rezepte/123/linsen-dal.html\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Linsen-Dal mit Spinat"))
                .andExpect(jsonPath("$.stepCount").value(4)));

        JsonNode recipe = read(getJson("/api/v1/recipes/" + summary.at("/id").asLong()));
        assertThat(recipe.at("/sourceType").asString()).isEqualTo("URL");
        assertThat(recipe.at("/sourceUrl").asString()).isEqualTo("https://www.chefkoch.de/rezepte/123/linsen-dal.html");
        assertThat(recipe.at("/servings").asInt()).isEqualTo(4);
    }

    @Test
    void reportsPagesWithoutRecipe() throws Exception {
        given(fetcher.fetch(anyString())).willReturn("<html><body>Nothing</body></html>");

        postJson("/api/v1/imports/url", "{\"url\": \"https://example.org\"}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void importsPastedText() throws Exception {
        postJson("/api/v1/imports/text", """
                {"title": "Reis", "ingredients": "200 g Basmati\\n400 ml Wasser",
                 "instructions": "Den Basmati waschen. Mit dem Wasser aufkochen."}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.stepCount").value(2));
    }

    private static String fixture() throws Exception {
        try (InputStream stream = ImportApiIntegrationTest.class.getResourceAsStream("/import/chefkoch-sample.html")) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
