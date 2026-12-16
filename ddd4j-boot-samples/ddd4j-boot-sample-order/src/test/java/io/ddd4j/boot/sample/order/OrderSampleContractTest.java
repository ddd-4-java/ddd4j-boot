package io.ddd4j.boot.sample.order;

import io.ddd4j.sample.order.application.AddOrderLineCommand;
import io.ddd4j.sample.order.application.CreateOrderCommand;
import io.ddd4j.sample.order.application.OrderApplicationService;
import io.ddd4j.sample.order.domain.OrderStatus;
import io.ddd4j.sample.order.jdbc.JdbcOutboxPort;
import io.ddd4j.sample.order.kafka.KafkaIntegrationEventPublisher;
import io.ddd4j.sample.order.redis.RedisIdempotencyPort;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import javax.sql.DataSource;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 校验旧订单示例能够独立交付，同时保留原有失败重试和消息语义。 */
class OrderSampleContractTest {

    @Test
    void exportsOrderCountersWithTheManagedPrometheusClient() {
        PrometheusMeterRegistry registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        try {
            registry.counter("sample.orders.placed").increment();
            String scrape = registry.scrape();
            assertTrue(scrape.contains("# TYPE sample_orders_placed_total counter"));
            assertTrue(Arrays.asList(scrape.split("\\R")).contains("sample_orders_placed_total 1.0"));
        } finally {
            registry.close();
        }
    }

    @Test
    void loadsLocalOrderClassesAndOneCopyOfEachMigration() throws IOException {
        URL module = OrderBootApplication.class.getProtectionDomain().getCodeSource().getLocation();
        for (Class<?> type : new Class<?>[] {OrderApplicationService.class, OrderStatus.class, JdbcOutboxPort.class,
                KafkaIntegrationEventPublisher.class, RedisIdempotencyPort.class}) {
            assertEquals(module, type.getProtectionDomain().getCodeSource().getLocation(), type.getName());
        }
        ClassLoader loader = OrderBootApplication.class.getClassLoader();
        for (String migration : new String[] {"V1__sample_order_outbox.sql",
                "V2__sample_order_outbox_delivery_lease.sql", "V3__sample_order_outbox_headers.sql"}) {
            String resource = "db/migration/" + migration;
            assertEquals(Collections.singletonList(new URL(module, resource)),
                    Collections.list(loader.getResources(resource)), migration);
        }
    }

    @Test
    void resolvesPostgresDriverAndRunsFlywayStrategyWithoutConnecting() {
        // 仅解析 PostgreSQL 驱动和数据库插件，用自定义迁移策略截获启动回调，不连接数据库。
        DataSource dataSource = Flyway.configure()
                .dataSource("jdbc:postgresql://127.0.0.1:1/order_test", null, null)
                .load().getConfiguration().getDataSource();
        AtomicReference<Flyway> initialized = new AtomicReference<>();
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(FlywayAutoConfiguration.class))
                .withBean(DataSource.class, () -> dataSource)
                .withBean(FlywayMigrationStrategy.class, () -> initialized::set)
                .run(context -> assertSame(context.getBean(Flyway.class), initialized.get()));
    }

    @Test
    void rejectedPaymentReleasesKeyAndSuccessfulReplayKeepsOneEvent() {
        InMemoryOrderAdapters ports = new InMemoryOrderAdapters();
        OrderApplicationService orders = new OrderApplicationService(ports, ports, ports, ports, ports);
        String id = orders.create(new CreateOrderCommand("ORDER-RETRY", "buyer-1", "Alice")).id();

        assertThrows(IllegalStateException.class, () -> orders.pay(id, "retry-1"));
        assertEquals(OrderStatus.DRAFT, orders.find(id).status());
        assertEquals(1, ports.pending(10).size());

        orders.addLine(new AddOrderLineCommand(id, "goods-1", "Book", 2, new BigDecimal("59.90")));
        assertEquals(OrderStatus.PAID, orders.pay(id, "retry-1").status());
        assertEquals(3, ports.pending(10).size());
        assertEquals(OrderStatus.PAID, orders.pay(id, "retry-1").status());
        assertEquals(3, ports.pending(10).size());
    }
}
