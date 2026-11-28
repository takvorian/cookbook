package de.tiktak.cookbook;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Base class for REST tests: full application against H2, every test rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public abstract class ApiTestSupport {

    protected static final String API_KEY = "test-api-key";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JsonMapper json;

    protected ResultActions getJson(String path) throws Exception {
        return mvc.perform(authorized(get(path)));
    }

    protected ResultActions postJson(String path, String body) throws Exception {
        return mvc.perform(authorized(post(path)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions putJson(String path, String body) throws Exception {
        return mvc.perform(authorized(put(path)).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    protected ResultActions deleteJson(String path) throws Exception {
        return mvc.perform(authorized(delete(path)));
    }

    protected JsonNode read(ResultActions result) throws Exception {
        return json.readTree(result.andReturn().getResponse().getContentAsString());
    }

    protected static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {
        return request.header("X-Api-Key", API_KEY).accept(MediaType.APPLICATION_JSON);
    }
}
