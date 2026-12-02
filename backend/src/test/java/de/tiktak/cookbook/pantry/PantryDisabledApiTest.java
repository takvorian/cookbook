package de.tiktak.cookbook.pantry;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import de.tiktak.cookbook.ApiTestSupport;

/** Without Grocy settings the cookbook works as before and the pantry endpoints say so. */
class PantryDisabledApiTest extends ApiTestSupport {

    @Test
    void reportsThePantryAsSwitchedOff() throws Exception {
        getJson("/api/v1/pantry").andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        getJson("/api/v1/recipes/1/availability").andExpect(status().isNotFound());
        postJson("/api/v1/recipes/1/cooked", "{}").andExpect(status().isNotFound());
    }
}
