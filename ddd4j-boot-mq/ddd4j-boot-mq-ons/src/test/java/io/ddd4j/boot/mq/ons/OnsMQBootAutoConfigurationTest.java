package io.ddd4j.boot.mq.ons;

import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicInteger;

import com.aliyun.openservices.ons.api.Producer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.ddd4j.boot.mq.core.config.Ddd4jMQAutoConfiguration;
import io.ddd4j.mq.lifecycle.MQStartupState;
import io.ddd4j.mq.ons.OnsMQClient;
import io.ddd4j.mq.ons.OnsProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link OnsMQBootAutoConfiguration} 契约测试。
 *
 * <p>覆盖：broker 匹配时默认装配 / broker 不匹配回退 / 缺类回退 / 用户 Bean 覆盖。
 */
class OnsMQBootAutoConfigurationTest {

    private final AtomicInteger producerStarts = new AtomicInteger();

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jMQAutoConfiguration.class, OnsMQBootAutoConfiguration.class))
            .withInitializer(context -> context.getBeanFactory().addBeanPostProcessor(
                    onsProducerTestFixture(context.getBeanFactory())))
            .withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.broker=ons");

    @Test
    void defaultAssemblyShouldCreateClientAndProperties() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(OnsMQClient.class);
            assertThat(context).hasSingleBean(OnsProperties.class);
            assertThat(producerStarts.get()).isEqualTo(1);
            assertThat(context.getBean(OnsMQClient.class).startupStatus().snapshot().state())
                    .isEqualTo(MQStartupState.READY);
        });
    }

    @Test
    void missingCloudCredentialsShouldAbortRequiredProducerStartup() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        Ddd4jMQAutoConfiguration.class, OnsMQBootAutoConfiguration.class))
                .withPropertyValues("ddd4j.mq.enabled=true", "ddd4j.mq.broker=ons")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasMessageContaining("Initialize MQ client [ons] failed");
                });
    }

    @Test
    void shouldBackOffWhenBrokerPropertyMismatch() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(OnsMQBootAutoConfiguration.class))
                .withPropertyValues("ddd4j.mq.broker=other")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(OnsMQClient.class);
                });
    }

    @Test
    void shouldBackOffWhenClientClassMissing() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader(OnsMQClient.class))
                .withConfiguration(AutoConfigurations.of(OnsMQBootAutoConfiguration.class))
                .withPropertyValues("ddd4j.mq.broker=ons")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(OnsMQClient.class);
                });
    }

    @Test
    void customClientShouldTakePrecedence() {
        runner.withUserConfiguration(CustomClientConfiguration.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(OnsMQClient.class);
                    CustomClientConfiguration custom = context.getBean(CustomClientConfiguration.class);
                    assertThat(context.getBean(OnsMQClient.class)).isSameAs(custom.client);
                    assertThat(context.getBean("customOnsMQClient")).isSameAs(custom.client);
                    assertThat(context).doesNotHaveBean("onsMQClient");
                    assertThat(producerStarts.get()).isZero();
                    assertThat(custom.starts.get()).isEqualTo(1);
                    assertThat(custom.client.startupStatus().snapshot().state()).isEqualTo(MQStartupState.READY);
                });
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomClientConfiguration {

        private final AtomicInteger starts = new AtomicInteger();
        private final OnsMQClient client = new OnsMQClient(producer(starts), new OnsProperties());

        @Bean
        OnsMQClient customOnsMQClient() {
            return client;
        }
    }

    private BeanPostProcessor onsProducerTestFixture(BeanFactory beanFactory) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessBeforeInitialization(Object bean, String beanName) {
                // 默认 Bean 先由自动配置创建，随后仅为它提供离线生产者。用户实例必须原样保留。
                if ("onsMQClient".equals(beanName) && bean instanceof OnsMQClient) {
                    return new OnsMQClient(producer(producerStarts), beanFactory.getBean(OnsProperties.class));
                }
                return bean;
            }
        };
    }

    private static Producer producer(AtomicInteger starts) {
        return (Producer) Proxy.newProxyInstance(Producer.class.getClassLoader(),
                new Class<?>[] {Producer.class}, (proxy, method, args) -> {
                    if ("start".equals(method.getName())) {
                        starts.incrementAndGet();
                        return null;
                    }
                    if ("isStarted".equals(method.getName())) {
                        return true;
                    }
                    if ("isClosed".equals(method.getName())) {
                        return false;
                    }
                    return null;
                });
    }
}
