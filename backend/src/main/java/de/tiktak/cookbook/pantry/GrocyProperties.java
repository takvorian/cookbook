package de.tiktak.cookbook.pantry;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Connection to Grocy, which keeps the pantry stock. Without URL and API key the
 * pantry features are switched off.
 *
 * @param url     base address of Grocy, e.g. {@code http://grocy}
 * @param apiKey  API key created in Grocy under "Manage API keys"
 * @param timeout connect and read timeout
 */
@ConfigurationProperties("cookbook.grocy")
public record GrocyProperties(String url, String apiKey, Duration timeout) {

    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(10);

    public GrocyProperties {
        timeout = timeout == null ? DEFAULT_TIMEOUT : timeout;
    }

    public boolean enabled() {
        return url != null && !url.isBlank() && apiKey != null && !apiKey.isBlank();
    }

    /** Address of the REST API; a placeholder while disabled, so the client can still be built. */
    String apiBaseUrl() {
        String base = url == null || url.isBlank() ? "http://localhost" : url.strip();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/api";
    }
}
