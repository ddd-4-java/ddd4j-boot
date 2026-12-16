package io.ddd4j.boot.sample.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

@RequiredArgsConstructor
class CatalogRequests {
    static final String GOODS = "{\"spuName\":\"Lunch\",\"skuCode\":\"S1\",\"skuName\":\"Weekday\","
            + "\"salePriceCent\":1250,\"shopId\":7}";
    static final String ORDER = "{\"shopId\":7,\"items\":[{\"skuCode\":\"S1\",\"quantity\":2}]}";
    static final String PAYMENT = "{\"paidAmountCent\":2500}";
    private final int port;
    // 保留 4xx 响应体，逐项校验 HTTP 状态和业务错误码。
    private final TestRestTemplate client = new TestRestTemplate(new RestTemplateBuilder()
            .requestFactory(() -> {
                SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
                // JDK 8 的流式 POST 收到 401 时会抛 HttpRetryException，保留原始状态和业务响应。
                factory.setOutputStreaming(false);
                return factory;
            })
            .setConnectTimeout(Duration.ofSeconds(15)).setReadTimeout(Duration.ofSeconds(15)));
    private final ObjectMapper json = new ObjectMapper();

    @SneakyThrows
    JsonNode send(String method, String path, String tenant, String body, int status, String... headers) {
        HttpHeaders requestHeaders = new HttpHeaders();
        requestHeaders.set("X-Tenant-Id", tenant);
        requestHeaders.setContentType("/auth/login".equals(path)
                ? MediaType.APPLICATION_FORM_URLENCODED : MediaType.APPLICATION_JSON);
        if (headers.length % 2 != 0) {
            throw new IllegalArgumentException("请求头必须按名称和值成对传入");
        }
        for (int index = 0; index < headers.length; index += 2) {
            requestHeaders.add(headers[index], headers[index + 1]);
        }
        HttpEntity<byte[]> request = new HttpEntity<>(
                body.isEmpty() ? null : body.getBytes(StandardCharsets.UTF_8), requestHeaders);
        URI uri = URI.create("http://127.0.0.1:" + port + path);
        ResponseEntity<byte[]> response = client.exchange(uri, HttpMethod.valueOf(method), request, byte[].class);
        assertEquals(status, response.getStatusCodeValue(), method + " " + path);
        JsonNode result = json.readTree(response.getBody());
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
