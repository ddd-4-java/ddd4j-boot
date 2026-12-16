package io.ddd4j.boot.sample.reactive;

import io.ddd4j.boot.sample.trade.domain.goods.model.GoodsSku;
import io.ddd4j.boot.sample.trade.domain.goods.model.GoodsSpu;
import io.ddd4j.boot.sample.trade.domain.trade.event.TradeOrderPaymentConfirmed;
import io.ddd4j.boot.sample.trade.infrastructure.r2dbc.R2dbcTradeSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.MountableFile;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Collections;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.MediaType.APPLICATION_JSON;

class ReactiveCatalogTest {
    private static final MySQLContainer<?> DATABASE = new MySQLContainer<>("mysql:8.4")
            .withConfigurationOverride("catalog-mysql84")
            .withTmpFs(Collections.singletonMap("/var/lib/mysql", "rw,size=512m"))
            // 本线 JDBC 容器仅支持单个初始化脚本，由 MySQL 按文件名顺序执行两份真实迁移。
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/catalog-trade/V1_0_0__catalog_trade.sql"),
                    "/docker-entrypoint-initdb.d/01-create.sql")
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql"),
                    "/docker-entrypoint-initdb.d/02-receipt.sql");
    private static ConfigurableApplicationContext context;
    private static WebTestClient http;

    @BeforeAll
    static void start() {
        DATABASE.start();
        context = new SpringApplicationBuilder(ReactiveCatalogApplication.class)
                .initializers(app -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(app,
                        "server.port=0", "spring.r2dbc.url=r2dbc:mysql://" + DATABASE.getHost() + ":"
                                + DATABASE.getMappedPort(3306) + "/" + DATABASE.getDatabaseName(),
                        "spring.r2dbc.username=" + DATABASE.getUsername(),
                        "spring.r2dbc.password=" + DATABASE.getPassword(),
                        "spring.r2dbc.pool.max-size=1", "spring.r2dbc.pool.initial-size=1")).run();
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        http = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port + "/api")
                .defaultHeader("X-Tenant-Id", "shop").build();
    }

    @AfterAll
    static void stop() {
        try {
            if (Objects.nonNull(context)) {
                context.close();
            }
        } finally {
            DATABASE.stop();
        }
    }

    @Test
    void cancellationRollsBackBothRowsAndReleasesConnection() throws Exception {
        R2dbcTradeSession session = context.getBean(R2dbcTradeSession.class);
        GoodsSpu item = GoodsSpu.listPackage("shop", "CANCELLED", "Lunch", 7L,
                GoodsSku.unlimited("shop", "C1", "Weekday", 1250L));
        CompletableFuture<Void> inserted = new CompletableFuture<>();
        CompletableFuture<Void> pending = session.execute("shop", (goods, orders) -> goods.save(item)
                .doOnNext(saved -> inserted.complete(null)).then(Mono.<Void>never())).toFuture();
        try {
            inserted.get(15, TimeUnit.SECONDS);
        } finally {
            assertTrue(pending.cancel(true));
        }
        // 取消后在同一租户通过 HTTP 重新使用两个唯一键，任何一行残留都会阻止重建。
        http.get().uri("/goods/CANCELLED").exchange().expectStatus().isNotFound();
        http.post().uri("/goods/CANCELLED").contentType(APPLICATION_JSON).bodyValue(
                "{\"spuName\":\"Lunch\",\"skuCode\":\"C1\",\"skuName\":\"Weekday\","
                        + "\"salePriceCent\":1250,\"shopId\":7}").exchange().expectStatus().isCreated();
    }

    @Test
    void servesOrdersOnReactiveThreadsAndPublishesOnlyOnce() {
        AtomicInteger confirmed = new AtomicInteger();
        context.addApplicationListener(event -> {
            if (event instanceof PayloadApplicationEvent
                    && ((PayloadApplicationEvent<?>) event).getPayload() instanceof TradeOrderPaymentConfirmed
                    && Schedulers.isInNonBlockingThread()) {
                confirmed.incrementAndGet();
            }
        });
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
