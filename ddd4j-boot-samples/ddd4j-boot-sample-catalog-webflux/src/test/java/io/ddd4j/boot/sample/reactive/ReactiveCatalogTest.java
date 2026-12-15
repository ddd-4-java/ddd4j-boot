package io.ddd4j.boot.sample.reactive;

import io.ddd4j.sample.domain.trade.event.TradeOrderPaymentConfirmed;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.testcontainers.containers.MySQLContainer;
import reactor.core.scheduler.Schedulers;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.http.MediaType.APPLICATION_JSON;

class ReactiveCatalogTest {
    @Test
    void servesOrdersOnReactiveThreadsAndPublishesOnlyOnce() {
        try (MySQLContainer<?> db = new MySQLContainer<>("mysql:8.4")
                .withInitScripts("db/catalog-trade/V1_0_0__catalog_trade.sql",
                            "db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql")) {
            db.start();
            try (ConfigurableApplicationContext context = new SpringApplicationBuilder(ReactiveCatalogApplication.class)
                    .initializers(app -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(app,
                            "server.port=0", "spring.r2dbc.url=r2dbc:mysql://" + db.getHost() + ":"
                                    + db.getMappedPort(3306) + "/" + db.getDatabaseName(),
                            "spring.r2dbc.username=" + db.getUsername(),
                            "spring.r2dbc.password=" + db.getPassword())).run()) {
                AtomicInteger confirmed = new AtomicInteger();
                context.addApplicationListener(event -> {
                    if (event instanceof PayloadApplicationEvent
                            && ((PayloadApplicationEvent<?>) event).getPayload() instanceof TradeOrderPaymentConfirmed
                            && Schedulers.isInNonBlockingThread()) {
                        confirmed.incrementAndGet();
                    }
                });
                int port = ((WebServerApplicationContext) context).getWebServer().getPort();
                WebTestClient http = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port + "/api")
                        .defaultHeader("X-Tenant-Id", "shop").build();
                http.post().uri("/goods/G").contentType(APPLICATION_JSON).bodyValue(
                        "{\"spuName\":\"Lunch\",\"skuCode\":\"S1\",\"skuName\":\"Weekday\","
                                + "\"salePriceCent\":1250,\"shopId\":7}").exchange().expectStatus().isCreated();
                http.post().uri("/orders/O").contentType(APPLICATION_JSON)
                        .bodyValue("{\"shopId\":7,\"items\":[{\"skuCode\":\"S1\",\"quantity\":2}]}")
                        .exchange().expectStatus().isCreated().expectBody().jsonPath("$.grossAmountCent").isEqualTo(2500);
                http.get().uri("/orders/O").header("X-Tenant-Id", "other").exchange().expectStatus().isNotFound();
                String payment = "{\"paidAmountCent\":2500}";
                http.post().uri("/orders/O/payment").contentType(APPLICATION_JSON)
                        .bodyValue(payment).exchange().expectStatus().isBadRequest();
                for (int attempt = 0; attempt < 2; attempt++) {
                    http.post().uri("/orders/O/payment").header("Idempotency-Key", "checkout")
                            .contentType(APPLICATION_JSON).bodyValue(payment).exchange().expectStatus().isOk()
                            .expectBody().jsonPath("$.paidAmountCent").isEqualTo(2500);
                }
                http.post().uri("/orders/O/payment").header("Idempotency-Key", "another-checkout")
                        .contentType(APPLICATION_JSON).bodyValue(payment).exchange().expectStatus().isEqualTo(409);
                assertEquals(1, confirmed.get());
                http.post().uri("/orders/O/fulfill").exchange().expectStatus().isOk()
                        .expectBody().jsonPath("$.fulfillmentState").isEqualTo("FULFILLED");
                http.post().uri("/orders/O/payment").header("Idempotency-Key", "checkout")
                        .contentType(APPLICATION_JSON).bodyValue(payment).exchange().expectStatus().isOk()
                        .expectBody().jsonPath("$.fulfillmentState").isEqualTo("PENDING");
                http.get().uri("/orders/O").exchange().expectStatus().isOk()
                        .expectBody().jsonPath("$.fulfillmentState").isEqualTo("FULFILLED");
                assertEquals(1, confirmed.get());
            }
        }
    }
}
