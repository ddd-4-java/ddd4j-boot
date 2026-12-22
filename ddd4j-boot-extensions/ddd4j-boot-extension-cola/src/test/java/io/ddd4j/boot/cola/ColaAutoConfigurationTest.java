package io.ddd4j.boot.cola;

import com.alibaba.cola.catchlog.CatchAndLog;
import com.alibaba.cola.exception.BizException;
import io.ddd4j.boot.cola.exception.ColaExceptionHandler;
import io.ddd4j.boot.cola.handler.Ddd4jResponseHandler;
import io.ddd4j.core.api.R;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link ColaAutoConfiguration} 契约测试。
 *
 * <p>覆盖：默认装配（enabled matchIfMissing=true）/ 显式关闭 / 缺类回退 / 用户 Bean 覆盖。
 */
class ColaAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ColaAutoConfiguration.class));

    @Test
    void catchLogShouldInterceptBusinessFailureThroughTheManagedProxy() {
        runner.withBean(OrderService.class).run(context -> {
            assertThat(context).hasNotFailed();
            OrderService orders = context.getBean(OrderService.class);
            assertThat(AopUtils.isAopProxy(orders)).isTrue();
            R<?> response = orders.pay();
            assertThat(response.isOk()).isFalse();
            assertThat(response.getMsg()).isEqualTo("订单不可支付");
        });
    }

    @CatchAndLog
    static class OrderService {

        public R<?> pay() {
            throw new BizException("ORDER_REJECTED", "订单不可支付");
        }
    }

    @Test
    void defaultClasspathShouldNotBundleOptionalColaComponents() {
        ClassLoader loader = getClass().getClassLoader();
        assertThat(ClassUtils.isPresent("com.alibaba.cola.statemachine.StateMachine", loader)).isFalse();
        assertThat(ClassUtils.isPresent("com.alibaba.cola.domain.DomainFactory", loader)).isFalse();
        assertThat(ClassUtils.isPresent("com.alibaba.cola.extension.Extension", loader)).isFalse();
    }

    @Test
    void defaultAssemblyShouldRegisterResponseHandler() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(Ddd4jResponseHandler.class);
            assertThat(context).hasSingleBean(ColaExceptionHandler.class);
        });
    }

    @Test
    void shouldStayOffWhenExplicitlyDisabled() {
        runner.withPropertyValues("ddd4j.cola.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(Ddd4jResponseHandler.class));
    }

    @Test
    void shouldBackOffWhenColaMissing() {
        for (String component : new String[] {
                "com.alibaba.cola.catchlog.CatchAndLog", "com.alibaba.cola.catchlog.ResponseHandlerI",
                "com.alibaba.cola.dto.Response", "com.alibaba.cola.exception.BizException"}) {
            new ApplicationContextRunner()
                    .withClassLoader(new FilteredClassLoader(component))
                    .withConfiguration(AutoConfigurations.of(ColaAutoConfiguration.class))
                    .run(context -> {
                        assertThat(context).hasNotFailed();
                        assertThat(context).doesNotHaveBean(Ddd4jResponseHandler.class);
                    });
        }
    }

    @Test
    void customResponseHandlerShouldTakePrecedence() {
        runner.withUserConfiguration(CustomResponseHandlerConfiguration.class)
                .run(context -> assertThat(context.getBean(Ddd4jResponseHandler.class))
                        .isSameAs(context.getBean("customResponseHandler")));
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomResponseHandlerConfiguration {

        @Bean
        Ddd4jResponseHandler customResponseHandler() {
            return new Ddd4jResponseHandler();
        }
    }
}
