package io.ddd4j.boot.data.jpa;

import io.ddd4j.core.cqrs.query.Query;
import io.ddd4j.core.ddd.model.AggregateRoot;
import io.ddd4j.core.ddd.repository.RepositoryRegistry;
import io.ddd4j.data.jpa.repository.impl.BaseRepositoryImpl;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Id;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Ddd4jJpaAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jJpaAutoConfiguration.class));

    @Test
    void requiresPersistenceUnitAndRespectsOptOut() {
        runner.run(context -> assertThat(context).doesNotHaveBean(JpaRepositoryScope.class));
        configured().withPropertyValues("ddd4j.data.jpa.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(JpaRepositoryScope.class));
    }

    @Test
    void usesOnlySpringTransactionAndRestoresOuterRepositoryOnFailure() {
        configured().run(context -> {
            JpaRepositoryScope scope = context.getBean(JpaRepositoryScope.class);
            assertThatThrownBy(() -> scope.withRepository(Orders.class, "a", Orders::count))
                    .isInstanceOf(IllegalStateException.class);
            TransactionTemplate tx = new TransactionTemplate(
                    new JpaTransactionManager(context.getBean(EntityManagerFactory.class)));
            tx.executeWithoutResult(status -> scope.withRepository(Orders.class, "a", orders -> {
                orders.insert(1L, "a");
                orders.insert(2L, "b");
                assertThat(orders.count()).isEqualTo(1L);
                assertThatThrownBy(() -> scope.withRepository(Orders.class, "b", nested -> {
                    assertThat(RepositoryRegistry.repository(Order.class)).isSameAs(nested);
                    throw new IllegalArgumentException("取消");
                })).hasMessage("取消");
                assertThat(RepositoryRegistry.repository(Order.class)).isSameAs(orders);
                status.setRollbackOnly();
                return null;
            }));
            Long rows = tx.execute(status -> scope.withRepository(Orders.class, "a", Orders::count));
            assertThat(rows).isZero();
        });
    }

    private ApplicationContextRunner configured() {
        return runner.withBean("entityManagerFactory", LocalContainerEntityManagerFactoryBean.class, () -> {
            LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
            HibernateJpaVendorAdapter vendor = new HibernateJpaVendorAdapter();
            vendor.setGenerateDdl(true);
            factory.setJpaVendorAdapter(vendor);
            factory.setPackagesToScan(OrderRow.class.getPackage().getName());
            factory.setDataSource(new DriverManagerDataSource("jdbc:h2:mem:orders;DB_CLOSE_DELAY=-1"));
            return factory;
        });
    }

    static class Orders extends BaseRepositoryImpl<Order, OrderRow, OrderQuery, Long> {
        void insert(Long id, String tenant) {
            OrderRow row = new OrderRow();
            row.id = id;
            row.tenantId = tenant;
            entityManager.persist(row);
        }
    }

    static class Order extends AggregateRoot<Long> {
        private Long id;

        @Override
        public Long id() {
            return id;
        }
    }

    static class OrderQuery extends Query<Order> {
    }

    @Entity
    public static class OrderRow {
        @Id
        private Long id;
        private String tenantId;
        private boolean deleted;
    }
}
