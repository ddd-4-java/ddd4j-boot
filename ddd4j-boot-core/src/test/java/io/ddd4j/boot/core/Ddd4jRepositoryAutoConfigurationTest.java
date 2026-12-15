package io.ddd4j.boot.core;

import io.ddd4j.core.cqrs.command.CommandBus;
import io.ddd4j.core.cqrs.command.DefaultCommandBus;
import io.ddd4j.core.cqrs.query.Query;
import io.ddd4j.core.ddd.model.AggregateRoot;
import io.ddd4j.core.ddd.repository.AbstractAggregateRepository;
import io.ddd4j.core.ddd.repository.AggregateCrudRepository;
import io.ddd4j.core.ddd.repository.Repository;
import io.ddd4j.core.ddd.repository.RepositoryRegistry;
import io.ddd4j.core.exception.BizRuntimeException;
import io.ddd4j.spring.config.SpringCoreConfig;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Ddd4jRepositoryAutoConfiguration} 契约测试。
 *
 * <p>覆盖：默认装配 / 缺类回退 / Repository 自动注册 / CommandBus 用户覆盖 / 关闭对称清理。
 */
class Ddd4jRepositoryAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jRepositoryAutoConfiguration.class));

    @Test
    void defaultAssemblyShouldProvideCommandBusAndRegistrar() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(CommandBus.class);
            assertThat(context).hasSingleBean(Ddd4jRepositoryAutoConfiguration.Ddd4jRepositoryRegistrar.class);
        });
    }

    @Test
    void shouldBackOffWhenRepositoryRegistryClassMissing() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader(RepositoryRegistry.class))
                .withConfiguration(AutoConfigurations.of(Ddd4jRepositoryAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(CommandBus.class);
                });
    }

    @Test
    void repositoryBeanShouldBeRegisteredIntoRegistry() {
        runner.withUserConfiguration(TestRepositoryConfiguration.class)
                .run(context -> assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                        .isInstanceOf(TestOrderRepository.class));
    }

    @Test
    void customCommandBusShouldTakePrecedence() {
        runner.withUserConfiguration(CustomCommandBusConfiguration.class)
                .run(context -> assertThat(context.getBean(CommandBus.class))
                        .isSameAs(context.getBean("customCommandBus")));
    }

    @Test
    void closedContextShouldUnregisterRepositories() {
        ApplicationContextRunner cycleRunner = new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(Ddd4jRepositoryAutoConfiguration.class))
                .withUserConfiguration(TestRepositoryConfiguration.class);
        cycleRunner.run(context ->
                assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                        .isInstanceOf(TestOrderRepository.class));
        // context 已关闭：BaseContext 与静态注册表应被对称移除
        assertThatThrownBy(() -> RepositoryRegistry.repository(TestOrderAggregate.class))
                .isInstanceOf(BizRuntimeException.class);
        // 重建上下文应能重新注册，不残留上一次的实例
        cycleRunner.run(context ->
                assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                        .isInstanceOf(TestOrderRepository.class));
    }

    @Test
    void disabledShouldNeitherLoadCoreNorRegisterRepositories() {
        runner.withConfiguration(AutoConfigurations.of(Ddd4jCoreAutoConfiguration.class))
                .withUserConfiguration(TestRepositoryConfiguration.class)
                .withPropertyValues("ddd4j.enabled=false")
                .run(context -> {
                    assertThat(context).hasNotFailed().doesNotHaveBean(SpringCoreConfig.class)
                            .doesNotHaveBean(CommandBus.class)
                            .doesNotHaveBean(Ddd4jRepositoryAutoConfiguration.Ddd4jRepositoryRegistrar.class);
                    assertNoRepository();
                });
    }

    @Test
    void shouldResolveInheritedInterfaceAndGenericSuperclassAndRetainProxy() {
        runner.withBean(IndirectRepository.class).run(context ->
                assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                        .isSameAs(context.getBean(IndirectRepository.class)));
        for (boolean classProxy : new boolean[]{false, true}) {
            runner.withBean(Repository.class, () -> {
                ProxyFactory proxy = new ProxyFactory(new TypedRepository());
                proxy.setProxyTargetClass(classProxy);
                return (Repository<?, ?>) proxy.getProxy();
            }).run(context -> assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                    .isSameAs(context.getBean(Repository.class)));
        }
        assertNoRepository();
    }

    @Test
    void nestedAndFailedContextsShouldRestoreTheLiveRepository() {
        ApplicationContextRunner contexts = runner.withUserConfiguration(TestRepositoryConfiguration.class);
        contexts.run(first -> {
            contexts.run(second -> assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                    .isSameAs(second.getBean(TestOrderRepository.class)));
            assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                    .isSameAs(first.getBean(TestOrderRepository.class));
            contexts.withBean(SmartInitializingSingleton.class, () -> () -> {
                throw new IllegalStateException("startup failed");
            }).run(failed -> assertThat(failed).hasFailed());
            assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                    .isSameAs(first.getBean(TestOrderRepository.class));
        });
        assertNoRepository();
    }

    @Test
    void closingOlderContextMustNotRemoveOrResurrectItsBinding() {
        ApplicationContextRunner contexts = runner.withUserConfiguration(TestRepositoryConfiguration.class);
        contexts.run(first -> contexts.run(second -> {
            first.close();
            assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                    .isSameAs(second.getBean(TestOrderRepository.class));
        }));
        assertNoRepository();
    }

    @Test
    void externalRegistrationBeforeOrAfterContextShouldSurviveClose() {
        TestOrderRepository original = new TestOrderRepository();
        TestOrderRepository replacement = new TestOrderRepository();
        RepositoryRegistry.register(TestOrderAggregate.class, original);
        try {
            runner.withUserConfiguration(TestRepositoryConfiguration.class).run(context ->
                    assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                            .isSameAs(context.getBean(TestOrderRepository.class)));
            assertThat(RepositoryRegistry.repository(TestOrderAggregate.class)).isSameAs(original);
            runner.withUserConfiguration(TestRepositoryConfiguration.class).run(context ->
                    RepositoryRegistry.register(TestOrderAggregate.class, replacement));
            assertThat(RepositoryRegistry.repository(TestOrderAggregate.class)).isSameAs(replacement);
        } finally {
            RepositoryRegistry.unregister(TestOrderAggregate.class);
        }
    }

    @Test
    void nonGlobalRepositoriesMustNotBePromoted() {
        runner.withBean(TestOrderRepository.class, TestOrderRepository::new,
                        definition -> definition.setScope("prototype"))
                .run(context -> {
                    context.getBean(TestOrderRepository.class);
                    assertNoRepository();
                });
        runner.withBean(RelationalRepository.class, () -> new RelationalRepository(false)).run(context -> {
            assertThat(context).hasNotFailed();
            assertNoRepository();
            assertThatThrownBy(() -> RepositoryRegistry.repositoryForQuery(OrderQuery.class))
                    .isInstanceOf(BizRuntimeException.class);
        });
    }

    @Test
    void selfRegisteredGlobalModelAndQueryMustExposeAndReleaseTheSpringProxy() {
        ApplicationContextRunner managed = runner.withBean(Repository.class, () ->
                (Repository<?, ?>) new ProxyFactory(new RelationalRepository(true)).getProxy());
        managed.run(first -> {
            managed.run(second -> {
                assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                        .isSameAs(second.getBean(Repository.class));
                assertThat(RepositoryRegistry.repositoryForQuery(OrderQuery.class))
                        .isSameAs(second.getBean(Repository.class));
            });
            assertThat(RepositoryRegistry.repository(TestOrderAggregate.class))
                    .isSameAs(first.getBean(Repository.class));
            assertThat(RepositoryRegistry.repositoryForQuery(OrderQuery.class))
                    .isSameAs(first.getBean(Repository.class));
        });
        assertNoRepository();
        assertThatThrownBy(() -> RepositoryRegistry.repositoryForQuery(OrderQuery.class))
                .isInstanceOf(BizRuntimeException.class);
    }

    static class OrderQuery extends Query<TestOrderAggregate> {
    }

    static class RelationalRepository
            extends AbstractAggregateRepository<TestOrderAggregate, TestOrderAggregate, OrderQuery, Long>
            implements AggregateCrudRepository<TestOrderAggregate, Long> {

        RelationalRepository(boolean global) {
            super(global ? Scope.GLOBAL : Scope.SCOPED);
            registerToRegistry();
        }

        @Override
        public TestOrderAggregate toModel(TestOrderAggregate value) {
            return value;
        }

        @Override
        public TestOrderAggregate toPersistenceObject(TestOrderAggregate value) {
            return value;
        }

        @Override
        public Optional<TestOrderAggregate> findById(Long id) {
            return Optional.empty();
        }

        @Override
        public TestOrderAggregate save(TestOrderAggregate aggregate) {
            return aggregate;
        }

        @Override
        public boolean removeById(Long id) {
            return false;
        }
    }

    private static void assertNoRepository() {
        assertThatThrownBy(() -> RepositoryRegistry.repository(TestOrderAggregate.class))
                .isInstanceOf(BizRuntimeException.class);
    }

    interface OrderPort extends Repository<TestOrderAggregate, Long> {
    }

    static class IndirectRepository extends GenericRepository<TestOrderAggregate> implements OrderPort {
    }

    static class TypedRepository extends GenericRepository<TestOrderAggregate> {
    }

    static class GenericRepository<M extends AggregateRoot<Long>> implements Repository<M, Long> {

        @Override
        public Optional<M> findById(Long id) {
            return Optional.empty();
        }

        @Override
        public M save(M aggregate) {
            return aggregate;
        }
    }

    static class TestOrderAggregate extends AggregateRoot<Long> {

        private final Long id;

        TestOrderAggregate(Long id) {
            this.id = id;
        }

        @Override
        public Long id() {
            return id;
        }
    }

    static class TestOrderRepository implements Repository<TestOrderAggregate, Long> {

        @Override
        public Optional<TestOrderAggregate> findById(Long id) {
            return Optional.empty();
        }

        @Override
        public TestOrderAggregate save(TestOrderAggregate aggregate) {
            return aggregate;
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class TestRepositoryConfiguration {

        @Bean
        TestOrderRepository testOrderRepository() {
            return new TestOrderRepository();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomCommandBusConfiguration {

        @Bean
        CommandBus customCommandBus() {
            return new DefaultCommandBus(Collections.emptyList());
        }
    }
}
