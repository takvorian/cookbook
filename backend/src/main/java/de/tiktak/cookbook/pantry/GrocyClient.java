package de.tiktak.cookbook.pantry;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Calls Grocy's REST API. Every failure becomes a {@link PantryUnavailableException}. */
@Component
public class GrocyClient {

    static final String API_KEY_HEADER = "GROCY-API-KEY";
    /** Grocy's default shopping list. */
    static final long SHOPPING_LIST_ID = 1;

    private static final ParameterizedTypeReference<List<Grocy.Product>> PRODUCTS =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<List<Grocy.Conversion>> CONVERSIONS =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<List<Grocy.StockEntry>> STOCK =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<List<Grocy.ShoppingListItem>> SHOPPING_LIST =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<List<Grocy.StockLogEntry>> STOCK_LOG =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient rest;

    @Autowired
    public GrocyClient(GrocyProperties properties) {
        this(RestClient.builder().requestFactory(requestFactory(properties)), properties);
    }

    /** For tests: the builder may be bound to a mock server. */
    GrocyClient(RestClient.Builder builder, GrocyProperties properties) {
        this.rest = builder
                .baseUrl(properties.apiBaseUrl())
                .defaultHeader(API_KEY_HEADER, Objects.requireNonNullElse(properties.apiKey(), ""))
                .build();
    }

    public List<Grocy.Product> products() {
        return get("/objects/products", PRODUCTS);
    }

    List<Grocy.Conversion> conversions() {
        return get("/objects/quantity_unit_conversions_resolved", CONVERSIONS);
    }

    List<Grocy.StockEntry> stock() {
        return get("/stock", STOCK);
    }

    List<Grocy.ShoppingListItem> shoppingList() {
        return get("/objects/shopping_list", SHOPPING_LIST);
    }

    /** Consumes an amount in the product's stock unit and returns the ids of the transactions created. */
    List<String> consume(long productId, BigDecimal amount) {
        Map<String, Object> body = Map.of("amount", amount, "transaction_type", "consume", "spoiled", false);
        List<Grocy.StockLogEntry> log = call(() -> rest.post().uri("/stock/products/{id}/consume", productId)
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().body(STOCK_LOG));
        return log == null ? List.of()
                : log.stream().map(Grocy.StockLogEntry::transactionId).filter(Objects::nonNull).distinct().toList();
    }

    void undo(String transactionId) {
        call(() -> rest.post().uri("/stock/transactions/{id}/undo", transactionId).retrieve().toBodilessEntity());
    }

    /** Adds an amount in the product's stock unit to the default shopping list; Grocy adds it to an existing line. */
    void addToShoppingList(long productId, BigDecimal amount) {
        Map<String, Object> body = Map.of("product_id", productId, "list_id", SHOPPING_LIST_ID,
                "product_amount", amount);
        call(() -> rest.post().uri("/stock/shoppinglist/add-product")
                .contentType(MediaType.APPLICATION_JSON).body(body).retrieve().toBodilessEntity());
    }

    private <T> List<T> get(String path, ParameterizedTypeReference<List<T>> type) {
        List<T> result = call(() -> rest.get().uri(path).retrieve().body(type));
        return result == null ? List.of() : result;
    }

    private static <T> T call(Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientException failure) {
            throw new PantryUnavailableException(failure);
        }
    }

    private static JdkClientHttpRequestFactory requestFactory(GrocyProperties properties) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
        JdkClientHttpRequestFactory requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(properties.timeout());
        return requests;
    }
}
