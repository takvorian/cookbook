package de.tiktak.cookbook.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credentials of the single user.
 *
 * @param apiKey key expected in the {@code X-Api-Key} header of REST calls
 * @param web    login for the web interface
 */
@ConfigurationProperties("cookbook")
public record CredentialsProperties(String apiKey, Web web) {

    /**
     * @param user         login name
     * @param passwordHash password in Spring Security's encoded form, e.g. {@code {bcrypt}$2a$...}
     */
    public record Web(String user, String passwordHash) {
    }
}
