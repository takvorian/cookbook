package de.tiktak.cookbook;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Guards the i18n rule: every text exists in English and German, and every used key is defined. */
class MessagesConsistencyTest {

    private static final Path TEMPLATES = Path.of("src/main/resources/templates");
    private static final Path SOURCES = Path.of("src/main/java");
    private static final Pattern TEMPLATE_KEY = Pattern.compile("#\\{([\\w.]+)[}(]");
    private static final Pattern SOURCE_KEY = Pattern.compile("\"((?:error|recipe|validation)\\.[\\w.]+)\"");
    /** Keys built dynamically in templates, e.g. #{'mealSlot.' + ${slot}}. */
    private static final Pattern DYNAMIC_PREFIX = Pattern.compile("#\\{'([\\w.]+\\.)'");

    @Test
    void englishAndGermanHaveTheSameKeys() throws IOException {
        assertThat(load("messages_de.properties").stringPropertyNames())
                .containsExactlyInAnyOrderElementsOf(load("messages.properties").stringPropertyNames());
    }

    @Test
    void everyKeyUsedInTemplatesIsDefined() throws IOException {
        Set<String> defined = load("messages.properties").stringPropertyNames();
        assertThat(keysIn(TEMPLATES, TEMPLATE_KEY)).isSubsetOf(defined);
        for (String prefix : keysIn(TEMPLATES, DYNAMIC_PREFIX)) {
            assertThat(defined).as("keys with prefix %s", prefix).anyMatch(key -> key.startsWith(prefix));
        }
    }

    @Test
    void everyMessageKeyUsedInCodeIsDefined() throws IOException {
        assertThat(keysIn(SOURCES, SOURCE_KEY)).isSubsetOf(load("messages.properties").stringPropertyNames());
    }

    private static Set<String> keysIn(Path root, Pattern pattern) throws IOException {
        Set<String> keys = new TreeSet<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                Matcher matcher = pattern.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    keys.add(matcher.group(1));
                }
            }
        }
        return keys;
    }

    private static Properties load(String name) throws IOException {
        Properties properties = new Properties();
        try (InputStream stream = MessagesConsistencyTest.class.getResourceAsStream("/" + name)) {
            properties.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        }
        return properties;
    }
}
