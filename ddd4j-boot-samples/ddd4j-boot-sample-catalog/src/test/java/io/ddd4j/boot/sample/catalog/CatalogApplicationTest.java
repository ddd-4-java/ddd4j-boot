package io.ddd4j.boot.sample.catalog;

import io.ddd4j.sample.domain.trade.repository.TradeSession;
import io.ddd4j.sample.testkit.CatalogPersistenceAssertions;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.testcontainers.containers.MySQLContainer;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CatalogApplicationTest {
    private static final MySQLContainer<?> DATABASE = new MySQLContainer<>("mysql:8.4")
            .withInitScripts("db/catalog-trade/V1_0_0__catalog_trade.sql",
                    "db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql");

    @BeforeAll
    static void start() {
        DATABASE.start();
    }

    @AfterAll
    static void stop() {
        DATABASE.stop();
    }

    private SpringApplicationBuilder application(String adapter, String auth) {
        return new SpringApplicationBuilder(CatalogApplication.class)
                // 测试连接必须优先于宿主的 SPRING_DATASOURCE_URL 等环境配置。
                .initializers(context -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(context,
                        "server.port=0", "catalog.persistence=" + adapter, "catalog.auth=" + auth,
                        "spring.datasource.url=" + DATABASE.getJdbcUrl(),
                        "spring.datasource.username=" + DATABASE.getUsername(),
                        "spring.datasource.password=" + DATABASE.getPassword()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"mybatis", "jpa", "mybatisplus"})
    void sharesStorageAndHttpContracts(String adapter) {
        try (ConfigurableApplicationContext context = application(adapter, "local").run()) {
            CatalogPersistenceAssertions.verify(context.getBean(TradeSession.Transactions.class));
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            new CatalogRequests(port).verifyTransactions(adapter);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"shiro", "satoken"})
    void enforcesMembershipAndRevocation(String provider) {
        String writer = UUID.randomUUID().toString();
        String reader = UUID.randomUUID().toString();
        try (ConfigurableApplicationContext context = application("mybatis", provider)
                .initializers(app -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(app,
                        "catalog.tenant=" + provider, "catalog.reader-password=" + reader,
                        "catalog.writer-password=" + writer)).run()) {
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            CatalogRequests http = new CatalogRequests(port);
            String path = "/api/goods/SECURE";
            http.send("GET", path, provider, "", 401);
            http.login("writer", reader, 401);
            String header = provider.equals("shiro") ? "Authorization" : "satoken";
            String prefix = provider.equals("shiro") ? "Bearer " : "";
            String read = http.login("alice", reader, 200);
            String write = http.login("writer", writer, 200);
            assertFalse(read.isEmpty());
            assertFalse(write.isEmpty());
            assertEquals("writer", http.send("GET", "/auth/me", provider, "", 200,
                    header, prefix + write).path("loginId").asText());
            http.send("POST", path, provider, CatalogRequests.GOODS, 403, header, prefix + read);
            http.send("POST", path, provider, CatalogRequests.GOODS, 201, header, prefix + write);
            http.send("GET", path, provider, "", 200, header, prefix + read);
            http.send("GET", path, "other", "", 403, header, prefix + write);
            http.send("POST", "/orders/catalog/orders/SECURE", provider, CatalogRequests.ORDER,
                    403, header, prefix + read);
            http.send("POST", "/api/orders/SECURE/cancel", provider, "{}", 403, header, prefix + write);
            http.send("POST", "/auth/logout", provider, "{}", 200, header, prefix + write);
            http.send("GET", path, provider, "", 401, header, prefix + write);
        }
    }
}
