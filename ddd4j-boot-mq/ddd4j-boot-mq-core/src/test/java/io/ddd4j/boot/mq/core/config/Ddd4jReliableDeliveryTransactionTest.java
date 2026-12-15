package io.ddd4j.boot.mq.core.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import io.ddd4j.data.mq.store.jpa.entity.OutboxRecordEntity;
import io.ddd4j.mq.delivery.MQInboxStore;
import io.ddd4j.mq.delivery.MQOutboxRecord;
import io.ddd4j.mq.delivery.MQOutboxSender;
import io.ddd4j.mq.integration.IntegrationEventEnvelope;
import io.ddd4j.mq.integration.PublishResult;
import io.ddd4j.mq.integration.ReliableEventWriter;
import io.ddd4j.spring.delivery.SpringOutboxDispatcher;
import org.h2.jdbcx.JdbcConnectionPool;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证真实 JPA 事务下的 Outbox 回滚、失败重试及 Inbox 去重。 */
class Ddd4jReliableDeliveryTransactionTest {

    @Test
    void dispatchesOnlyCommittedEventsAndDeduplicatesPerConsumer() {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        List<MQOutboxRecord> sent = new ArrayList<>();
        AtomicBoolean reject = new AtomicBoolean(true);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(Ddd4jReliableDeliveryAutoConfiguration.class,
                        HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class))
                .withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.reliable.enabled=true",
                        "spring.jpa.hibernate.ddl-auto=create-drop")
                .withUserConfiguration(Inputs.class)
                .withBean(MQOutboxSender.class, () -> record -> {
                    if (reject.getAndSet(false)) {
                        throw new IllegalStateException("broker unavailable");
                    }
                    sent.add(record);
                })
                .run(context -> {
                    assertThat(context).hasSingleBean(ReliableEventWriter.class);
                    ReliableEventWriter writer = context.getBean(ReliableEventWriter.class);
                    SpringOutboxDispatcher dispatcher = context.getBean(SpringOutboxDispatcher.class);
                    MQInboxStore inbox = context.getBean(MQInboxStore.class);
                    TransactionTemplate transaction = context.getBean(TransactionTemplate.class);
                    ObjectMapper mapper = context.getBean(ObjectMapper.class);
                    IntegrationEventEnvelope event = mapper.readValue(
                            "{\"eventId\":\"e-1\",\"eventType\":\"order.created\",\"schemaVersion\":1,"
                            + "\"aggregateType\":\"Order\",\"aggregateId\":\"o-1\",\"tenantId\":\"shop-a\","
                            + "\"occurredAt\":\"2026-12-01T00:00:00Z\",\"payload\":{\"amount\":12}}",
                            IntegrationEventEnvelope.class);

                    transaction.executeWithoutResult(status -> {
                        writer.append(event, "orders", now);
                        status.setRollbackOnly();
                    });
                    assertThat(dispatcher.dispatch("worker", 1, now).claimed()).isZero();
                    assertThat(writer.append(event, "orders", now)).isEqualTo(PublishResult.STORED_FOR_RETRY);
                    assertThat(dispatcher.dispatch("worker", 1, now).rescheduled()).isOne();
                    assertThat(sent).isEmpty();
                    Instant retry = now.plusSeconds(3600);
                    assertThat(dispatcher.dispatch("worker", 1, retry).published()).isOne();
                    assertThat(dispatcher.dispatch("worker", 1, retry).claimed()).isZero();
                    assertThat(sent).hasSize(1);
                    String payload = sent.get(0).payload();
                    assertThat(mapper.readTree(payload).path("occurredAt").textValue()).isEqualTo(now.toString());
                    assertThat(mapper.readValue(payload, IntegrationEventEnvelope.class)).isEqualTo(event);

                    assertThatThrownBy(() -> inbox.recordIfAbsent("billing", "e-1", retry))
                            .isInstanceOf(IllegalStateException.class).hasMessageContaining("active consumer transaction");
                    transaction.executeWithoutResult(status -> {
                        assertThat(inbox.recordIfAbsent("billing", "e-1", retry)).isTrue();
                        status.setRollbackOnly();
                    });
                    transaction.executeWithoutResult(status ->
                            assertThat(inbox.recordIfAbsent("billing", "e-1", retry)).isTrue());
                    transaction.executeWithoutResult(status -> {
                        assertThat(inbox.recordIfAbsent("billing", "e-1", retry)).isFalse();
                        assertThat(inbox.recordIfAbsent("inventory", "e-1", retry)).isTrue();
                    });
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = OutboxRecordEntity.class)
    static class Inputs {
        @Bean(destroyMethod = "dispose")
        JdbcConnectionPool dataSource() {
            return JdbcConnectionPool.create("jdbc:h2:mem:" + UUID.randomUUID(), "sa", "");
        }

        @Bean
        ObjectMapper objectMapper() {
            return JsonMapper.builder().findAndAddModules()
                    .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS).build();
        }
    }
}
