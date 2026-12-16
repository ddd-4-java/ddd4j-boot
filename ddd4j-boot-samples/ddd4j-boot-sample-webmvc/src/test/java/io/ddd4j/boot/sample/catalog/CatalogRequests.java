package io.ddd4j.boot.sample.catalog;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

@RequiredArgsConstructor
class CatalogRequests {
    static final String GOODS = "{\"spuName\":\"Lunch\",\"skuCode\":\"S1\",\"skuName\":\"Weekday\","
            + "\"salePriceCent\":1250,\"shopId\":7}";
    static final String ORDER = "{\"shopId\":7,\"items\":[{\"skuCode\":\"S1\",\"quantity\":2}]}";
    static final String PAYMENT = "{\"paidAmountCent\":2500}";
    private final int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final ObjectMapper json = JsonMapper.builder().build();

    @SneakyThrows
    JsonNode send(String method, String path, String tenant, String body, int status, String... headers) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(15)).header("X-Tenant-Id", tenant)
                .header("Content-Type", "/auth/login".equals(path)
                        ? "application/x-www-form-urlencoded" : "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body));
        if (headers.length > 0) {
            request.headers(headers);
        }
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(status, response.statusCode(), method + " " + path);
        JsonNode result = json.readTree(response.body());
        assertEquals(status >= 400 ? status : 200, result.path("code").asInt(), path);
        return result.path("data");
    }

    String login(String username, String password, int status) {
        String body = "username=" + username + "&password=" + password;
        return send("POST", "/auth/login", "unused", body, status).path("token").asText();
    }

    void verifyTransactions(String tenant) {
        String goods = "/api/goods/LUNCH";
        String order = "/api/orders/BUY";
        String payment = order + "/payment";
        send("POST", goods, tenant, GOODS, 201);
        send("POST", goods, tenant, GOODS, 409);
        send("GET", goods, "other", "", 404);
        send("POST", order, tenant, ORDER.replace(":7", ":8"), 404);
        send("GET", order, tenant, "", 404);
        assertEquals(2500, send("POST", order, tenant, ORDER, 201).path("grossAmountCent").asLong());
        assertEquals(1250, send("GET", goods, tenant, "", 200).at("/skus/0/salePriceCent").asLong());
        send("PUT", goods + "/skus/prices", tenant, "{\"prices\":{\"S1\":1600}}", 200);
        send("PUT", goods + "/skus/prices", tenant, "{\"prices\":{\"S1\":20,\"missing\":50}}", 404);
        assertEquals(1600, send("GET", goods, tenant, "", 200).at("/skus/0/salePriceCent").asLong());
        assertEquals(1250, send("GET", order, tenant, "", 200).at("/items/0/unitPriceCent").asLong());
        send("POST", payment, tenant, PAYMENT, 400);
        for (int attempt = 0; attempt < 2; attempt++) {
            assertEquals(2500, send("POST", payment, tenant, PAYMENT, 200,
                    "Idempotency-Key", "checkout").path("paidAmountCent").asLong());
        }
        send("POST", payment, tenant, "{\"paidAmountCent\":2501}", 409, "Idempotency-Key", "checkout");
        send("POST", payment, tenant, PAYMENT, 409, "Idempotency-Key", "another-checkout");
        send("GET", order, "other", "", 404);
        assertEquals("FULFILLED", send("POST", order + "/fulfill", tenant, "{}", 200)
                .path("fulfillmentState").asText());
        assertEquals("PENDING", send("POST", payment, tenant, PAYMENT, 200,
                "Idempotency-Key", "checkout").path("fulfillmentState").asText());
        assertEquals("FULFILLED", send("GET", order, tenant, "", 200).path("fulfillmentState").asText());
        send("POST", "/api/orders/RETURN", tenant, ORDER, 201);
        send("POST", "/api/orders/RETURN/cancel", tenant, "{}", 200);
        send("POST", "/api/orders/RETURN/fulfill", tenant, "{}", 409);
    }

    void verifyProjection(String tenant) {
        String prefix = "/orders/catalog";
        String command = prefix + "/orders/PROJ";
        send("POST", command, tenant, ORDER, 201);
        send("GET", command, tenant, "", 404);
        send("POST", prefix + "/projections/orders/PROJ", "other", "{}", 404);
        send("POST", prefix + "/projections/orders/PROJ", tenant, "{}", 200);
        assertEquals(3200, send("GET", command, tenant, "", 200).path("grossAmountCent").asLong());
        send("GET", command, "other", "", 404);
    }
}
