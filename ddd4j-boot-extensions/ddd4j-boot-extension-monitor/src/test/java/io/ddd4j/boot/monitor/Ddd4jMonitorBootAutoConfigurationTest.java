package io.ddd4j.boot.monitor;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.core.Context;
import io.ddd4j.extension.monitor.config.BaseMonitorProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Ddd4jMonitorBootAutoConfiguration} 契约测试。
 *
 * <p>覆盖：默认装配 / 缺类回退 / 用户 Bean 覆盖。
 */
class Ddd4jMonitorBootAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jMonitorBootAutoConfiguration.class));

    @Test
    void shouldResolvePatchedReceiverAndCompatibleConfigurationLock() throws NoSuchMethodException {
        // 1.4.14 修复接收器，当前 Boot 编译时依赖返回 Object 的锁方法。
        assertThat(LoggerContext.class.getPackage().getImplementationVersion()).isEqualTo("1.4.14");
        assertThat(Context.class.getPackage().getImplementationVersion()).isEqualTo("1.4.14");
        assertThat(LoggerContext.class.getMethod("getConfigurationLock").getReturnType()).isEqualTo(Object.class);
    }

    @Test
    void defaultAssemblyShouldBindMonitorProperties() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(BaseMonitorProperties.class);
        });
    }

    @Test
    void shouldBackOffWhenLogbackMissing() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader("ch.qos.logback.classic.LoggerContext"))
                .withConfiguration(AutoConfigurations.of(Ddd4jMonitorBootAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(BaseMonitorProperties.class);
                });
    }

    @Test
    void customPropertiesShouldTakePrecedence() {
        runner.withUserConfiguration(CustomPropertiesConfiguration.class)
                .run(context -> assertThat(context.getBean(BaseMonitorProperties.class))
                        .isSameAs(context.getBean("customMonitorProperties")));
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomPropertiesConfiguration {

        @Bean
        BaseMonitorProperties customMonitorProperties() {
            return new BaseMonitorProperties();
        }
    }
}
