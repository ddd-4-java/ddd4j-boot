package io.ddd4j.boot.mq.core.config;

import io.ddd4j.mq.delivery.MQInboxStore;
import io.ddd4j.mq.delivery.MQOutboxSender;
import io.ddd4j.data.mq.store.jpa.JpaMQOutboxStore;
import io.ddd4j.mq.integration.PublishResult;
import io.ddd4j.mq.integration.ReliableEventWriter;
import io.ddd4j.spring.delivery.SpringIntegrationEventWriter;
import io.ddd4j.spring.delivery.SpringOutboxDispatcher;
import javax.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * 可靠投递 Boot 装配的开关、条件回退和用户覆盖契约。
 */
class Ddd4jReliableDeliveryAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jReliableDeliveryAutoConfiguration.class));

    @Test
    void staysDisabledByDefault() {
        runner.withPropertyValues("ddd4j.mq.enabled=true").withUserConfiguration(JpaInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ReliableEventWriter.class);
                    assertThat(context).doesNotHaveBean(MQInboxStore.class);
                    assertThat(context).doesNotHaveBean(SpringOutboxDispatcher.class);
                });
    }

    @Test
    void assemblesWriterInboxAndDispatcherWhenEnabled() {
        enabledRunner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ReliableEventWriter.class);
            assertThat(context.getBean(ReliableEventWriter.class)).isInstanceOf(SpringIntegrationEventWriter.class);
            assertThat(context).hasSingleBean(MQInboxStore.class);
            assertThat(context).hasSingleBean(SpringOutboxDispatcher.class);
        });
    }

    @Test
    void missingBrokerOnlyBacksOffDispatcher() {
        runner.withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.reliable.enabled=true")
                .withUserConfiguration(JpaOnlyInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ReliableEventWriter.class);
                    assertThat(context).hasSingleBean(MQInboxStore.class);
                    assertThat(context).doesNotHaveBean(SpringOutboxDispatcher.class);
                });
    }

    @Test
    void userWriterTakesPrecedence() {
        enabledRunner().withUserConfiguration(CustomWriterConfiguration.class)
                .run(context -> assertThat(context.getBean(ReliableEventWriter.class))
                        .isSameAs(context.getBean("customWriter")));
    }

    @Test
    void missingJpaDeliveryAdapterBacksOffWholeConfiguration() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader(JpaMQOutboxStore.class))
                .withConfiguration(AutoConfigurations.of(Ddd4jReliableDeliveryAutoConfiguration.class))
                .withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.reliable.enabled=true")
                .withUserConfiguration(JpaInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ReliableEventWriter.class);
                });
    }

    @Test
    void autoConfigurationIsRegisteredThroughBootImports() {
        assertThat(SpringFactoriesLoader.loadFactoryNames(EnableAutoConfiguration.class, getClass().getClassLoader()))
                .contains(Ddd4jReliableDeliveryAutoConfiguration.class.getName());
    }

    @Test
    void respectsGlobalAndMqSwitches() {
        for (String disabled : new String[]{"ddd4j.enabled=false", "ddd4j.mq.enabled=false"}) {
            enabledRunner().withPropertyValues(disabled).run(context -> {
                assertThat(context).hasNotFailed();
                assertThat(context).doesNotHaveBean(ReliableEventWriter.class);
                assertThat(context).doesNotHaveBean(MQInboxStore.class);
                assertThat(context).doesNotHaveBean(SpringOutboxDispatcher.class);
            });
        }
    }

    @Test
    void missingTransactionManagerDoesNotAdvertiseTransactionalWriterOrInbox() {
        runner.withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.reliable.enabled=true")
                .withBean(EntityManagerFactory.class, () -> mock(EntityManagerFactory.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ReliableEventWriter.class);
                    assertThat(context).doesNotHaveBean(MQInboxStore.class);
                });
    }

    @Test
    void brokenInboxIsNotSilentlyReplaced() {
        enabledRunner().withBean(MQInboxStore.class, () -> {
            throw new IllegalStateException("inbox unavailable");
        }).run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasRootCauseMessage("inbox unavailable");
        });
    }

    private ApplicationContextRunner enabledRunner() {
        return runner.withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.reliable.enabled=true")
                .withUserConfiguration(JpaInfrastructure.class);
    }

    @Configuration(proxyBeanMethods = false)
    static class JpaOnlyInfrastructure {
        @Bean
        EntityManagerFactory entityManagerFactory() {
            return mock(EntityManagerFactory.class);
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return mock(PlatformTransactionManager.class);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class JpaInfrastructure extends JpaOnlyInfrastructure {
        @Bean
        MQOutboxSender outboxSender() {
            return record -> {
            };
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomWriterConfiguration {
        @Bean
        ReliableEventWriter customWriter() {
            return (event, destination, availableAt) -> PublishResult.STORED_FOR_RETRY;
        }
    }
}
