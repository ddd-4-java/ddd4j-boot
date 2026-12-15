package io.ddd4j.boot.core;

import io.ddd4j.core.cqrs.readmodel.EventChunk;
import io.ddd4j.core.cqrs.readmodel.EventChunkReader;
import io.ddd4j.core.cqrs.readmodel.ProjectionMetrics;
import io.ddd4j.core.cqrs.readmodel.ProjectionRunner;
import io.ddd4j.core.cqrs.readmodel.ProjectionService;
import io.ddd4j.core.cqrs.readmodel.ProjectionView;
import io.ddd4j.data.event.store.jpa.entity.ProjectionPositionEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.h2.jdbcx.JdbcConnectionPool;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.orm.jpa.SharedEntityManagerCreator;

import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** 用 Boot 创建的 JPA 事务管理器验证投影视图和检查点的提交边界。 */
class Ddd4jProjectionTransactionTest {

    @Test
    @SuppressWarnings("unchecked")
    void rollsBackViewFailureAndSkipsStaleReplay() {
        ProjectionMetrics metrics = mock(ProjectionMetrics.class);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(Ddd4jProjectionAutoConfiguration.class,
                        HibernateJpaAutoConfiguration.class, TransactionAutoConfiguration.class))
                .withPropertyValues("ddd4j.projection.durable.enabled=true", "spring.jpa.hibernate.ddl-auto=create-drop")
                .withBean(ProjectionMetrics.class, () -> metrics)
                .withUserConfiguration(Inputs.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(ProjectionRunner.class);
                    ProjectionRunner<String> runner = context.getBean(ProjectionRunner.class);
                    EntityManager manager = SharedEntityManagerCreator.createSharedEntityManager(
                            context.getBean(EntityManagerFactory.class));
                    AtomicInteger attempts = new AtomicInteger();
                    ProjectionView<String> view = new ProjectionView<String>() {
                        @Override
                        public String getName() {
                            return "orders";
                        }

                        @Override
                        public String getCron() {
                            return "";
                        }

                        @Override
                        public Collection<String> getEventTypes() {
                            return Collections.singleton("created");
                        }

                        @Override
                        public void handleEvents(Collection<String> events) {
                            assertThat(events).containsExactly("order-1");
                            manager.persist(new ProjectionPositionEntity("orders-view", 1L));
                            manager.flush();
                            if (attempts.incrementAndGet() == 1) {
                                throw new IllegalStateException("view failed");
                            }
                        }
                    };

                    assertThatThrownBy(() -> runner.runOnce(view)).hasMessage("view failed");
                    verify(metrics).onRunFailed(eq("orders"), isA(IllegalStateException.class));
                    assertThat(manager.find(ProjectionPositionEntity.class, "orders-view")).isNull();
                    assertThat(manager.find(ProjectionPositionEntity.class, "orders")).isNull();

                    runner.runOnce(view);
                    verify(metrics).onRunCompleted(eq("orders"), eq(1), anyLong(), eq(7L));
                    assertThat(manager.find(ProjectionPositionEntity.class, "orders-view").getNextEventNumber())
                            .isEqualTo(1L);
                    assertThat(manager.find(ProjectionPositionEntity.class, "orders").getNextEventNumber())
                            .isEqualTo(7L);
                    // 模拟另一个执行器仍读到位置 0，提交器必须跳过已经完成的视图工作。
                    runner.runOnce(view);
                    assertThat(attempts).hasValue(2);
                    verify(metrics).onRunCompleted(eq("orders"), eq(1), anyLong(), eq(0L));
                });
    }

    @Configuration(proxyBeanMethods = false)
    @EntityScan(basePackageClasses = ProjectionPositionEntity.class)
    static class Inputs {
        @Bean(destroyMethod = "dispose")
        JdbcConnectionPool dataSource() {
            return JdbcConnectionPool.create("jdbc:h2:mem:" + UUID.randomUUID(), "sa", "");
        }

        @Bean
        ProjectionService projectionService() {
            return mock(ProjectionService.class);
        }

        @Bean
        EventChunkReader<String> eventChunkReader() {
            return (stream, from, limit, types) -> new EventChunk<>(Collections.singletonList("order-1"), 7L);
        }
    }
}
