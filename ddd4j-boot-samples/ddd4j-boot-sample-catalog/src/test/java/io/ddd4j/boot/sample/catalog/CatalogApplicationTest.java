package io.ddd4j.boot.sample.catalog;

import io.ddd4j.core.constant.ContextConstants;
import io.ddd4j.core.context.ThreadContext;
import io.ddd4j.boot.sample.trade.domain.goods.model.GoodsSku;
import io.ddd4j.boot.sample.trade.domain.goods.model.GoodsSpu;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.boot.sample.trade.testkit.CatalogPersistenceAssertions;
import javax.persistence.EntityManagerFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.utility.MountableFile;

import java.util.Collections;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogApplicationTest {
    private static final MySQLContainer<?> DATABASE = new MySQLContainer<>("mysql:8.4")
            .withConfigurationOverride("catalog-mysql84")
            .withTmpFs(Collections.singletonMap("/var/lib/mysql", "rw,size=512m"))
            // 本线 JDBC 容器仅支持单个初始化脚本，由 MySQL 按文件名顺序执行两份真实迁移。
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/catalog-trade/V1_0_0__catalog_trade.sql"),
                    "/docker-entrypoint-initdb.d/01-create.sql")
            .withCopyFileToContainer(MountableFile.forClasspathResource("db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql"),
                    "/docker-entrypoint-initdb.d/02-receipt.sql");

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
            boolean jpa = "jpa".equals(adapter);
            assertEquals(jpa ? 1 : 0, context.getBeansOfType(EntityManagerFactory.class).size());
            assertEquals(jpa ? 0 : 1, context.getBeansOfType(SqlSessionTemplate.class).size());
            TradeSession.Transactions transactions = context.getBean(TradeSession.Transactions.class);
            verifySpringTransaction(transactions, context.getBean(PlatformTransactionManager.class), adapter);
            CatalogPersistenceAssertions.verify(transactions);
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            new CatalogRequests(port).verifyTransactions(adapter);
        }
    }

    private void verifySpringTransaction(TradeSession.Transactions transactions,
                                         PlatformTransactionManager manager, String tenant) {
        try (ThreadContext.Scope request = ThreadContext.open()) {
            ThreadContext.set(ContextConstants.TENANT_ID, "caller");
            IllegalStateException rollback = new IllegalStateException("写入子项后回滚");
            assertSame(rollback, assertThrows(IllegalStateException.class, () -> transactions.execute(tenant, session -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                assertEquals(tenant, ThreadContext.get(ContextConstants.TENANT_ID));
                GoodsSku sku = GoodsSku.unlimited(tenant, "ROLLBACK-SKU", "Lunch", 100L);
                session.goods().save(GoodsSpu.listPackage(tenant, "ROLLBACK", "Lunch", 7L, sku));
                throw rollback;
            })));
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals("caller", ThreadContext.get(ContextConstants.TENANT_ID));
            assertThrows(NoSuchElementException.class, () -> transactions.execute(tenant,
                    session -> session.goods().findByCode("ROLLBACK")));

            // 应用服务在 execute 返回后发布事件。不能在外层事务提交前返回成功结果。
            new TransactionTemplate(manager).executeWithoutResult(status ->
                    assertThrows(IllegalStateException.class, () -> transactions.execute(tenant, session -> null)));
            assertEquals("caller", ThreadContext.get(ContextConstants.TENANT_ID));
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
