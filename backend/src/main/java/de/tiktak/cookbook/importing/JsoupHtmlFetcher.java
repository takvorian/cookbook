package de.tiktak.cookbook.importing;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Set;

import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

@Component
class JsoupHtmlFetcher implements HtmlFetcher {

    private static final Set<String> ALLOWED_SCHEMES = Set.of("http", "https");

    private final ImportProperties properties;

    JsoupHtmlFetcher(ImportProperties properties) {
        this.properties = properties;
    }

    @Override
    public String fetch(String url) {
        requireWebUrl(url);
        try {
            return Jsoup.connect(url)
                    .userAgent(properties.userAgent())
                    .timeout((int) properties.timeout().toMillis())
                    .followRedirects(true)
                    .get()
                    .outerHtml();
        } catch (IOException | IllegalArgumentException failure) {
            throw new ImportFailedException("error.import.fetchFailed", url);
        }
    }

    static void requireWebUrl(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || !ALLOWED_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT)) || uri.getHost() == null) {
                throw new ImportFailedException("error.import.invalidUrl", url);
            }
        } catch (URISyntaxException invalid) {
            throw new ImportFailedException("error.import.invalidUrl", url);
        }
    }
}
