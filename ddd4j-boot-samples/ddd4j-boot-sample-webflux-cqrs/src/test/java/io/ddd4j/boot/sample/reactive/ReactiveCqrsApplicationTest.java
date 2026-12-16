package io.ddd4j.boot.sample.reactive;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.MountableFile;

import java.util.Collections;
import java.util.Objects;

import static org.springframework.http.MediaType.APPLICATION_JSON;

class ReactiveCqrsApplicationTest {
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
        context = new SpringApplicationBuilder(ReactiveCqrsApplication.class)
                .initializers(app -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(app,
                        "server.port=0", "spring.r2dbc.url=r2dbc:mysql://" + DATABASE.getHost() + ":"
                                + DATABASE.getMappedPort(3306) + "/" + DATABASE.getDatabaseName(),
                        "spring.r2dbc.username=" + DATABASE.getUsername(),
                        "spring.r2dbc.password=" + DATABASE.getPassword(),
                        "spring.r2dbc.pool.max-size=1", "spring.r2dbc.pool.initial-size=1")).run();
        int port = ((WebServerApplicationContext) context).getWebServer().getPort();
        http = WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port)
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
    void writesThroughCommandsAndRefreshesTenantScopedProjection() {
        String order = "/orders/catalog/orders/O";
        String projection = "/orders/catalog/projections/orders/O";
        http.post().uri("/orders/catalog/goods/G").contentType(APPLICATION_JSON)
                .bodyValue("{\"spuName\":\"Lunch\",\"skuCode\":\"S1\",\"skuName\":\"Weekday\","
                        + "\"salePriceCent\":1250,\"shopId\":7}").exchange().expectStatus().isCreated();
        http.post().uri(order).contentType(APPLICATION_JSON)
                .bodyValue("{\"shopId\":7,\"items\":[{\"skuCode\":\"S1\",\"quantity\":2}]}")
                .exchange().expectStatus().isCreated().expectBody().jsonPath("$.grossAmountCent").isEqualTo(2500);

        // 写模型已经提交，但读模型必须等到明确推进投影后才可见。
        http.get().uri("/api/orders/O").exchange().expectStatus().isOk();
        http.get().uri(order).exchange().expectStatus().isNotFound();
        http.post().uri(projection).header("X-Tenant-Id", "other").exchange().expectStatus().isNotFound();
        http.post().uri(projection).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.orderState").isEqualTo("AWAITING_PAYMENT");
        http.get().uri(order).header("X-Tenant-Id", "other").exchange().expectStatus().isNotFound();

        http.post().uri(order + "/payment").header("Idempotency-Key", "checkout")
                .contentType(APPLICATION_JSON).bodyValue("{\"paidAmountCent\":2500}").exchange()
                .expectStatus().isOk().expectBody().jsonPath("$.orderState").isEqualTo("CONFIRMED");
        http.get().uri(order).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.orderState").isEqualTo("AWAITING_PAYMENT");
        http.post().uri(projection).exchange().expectStatus().isOk();
        http.get().uri(order).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.orderState").isEqualTo("CONFIRMED")
                .jsonPath("$.paidAmountCent").isEqualTo(2500)
                .jsonPath("$.items[0].unitPriceCent").isEqualTo(1250);
    }
}
