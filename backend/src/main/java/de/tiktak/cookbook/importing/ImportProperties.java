package de.tiktak.cookbook.importing;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for loading recipe web pages.
 *
 * @param userAgent sent with each request; some sites reject unknown clients
 * @param timeout   connect and read timeout
 */
@ConfigurationProperties("cookbook.import")
public record ImportProperties(String userAgent, Duration timeout) {
}
