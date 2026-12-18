package io.ddd4j.boot.web.webflux;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.boot.core.Ddd4jCoreAutoConfiguration;
import io.ddd4j.web.webflux.Ddd4jWebFluxFilter;
import io.ddd4j.web.webflux.DefaultWebFluxConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.extension.web.server.ReactiveRequestContextHolder;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.DispatcherHandler;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.util.context.ContextView;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link Ddd4jWebFluxAutoConfiguration} 契约测试。
 *
 * <p>覆盖：Reactive 环境默认装配 / enabled=false / 非 Reactive 回退 / 缺类回退 / 用户 Bean 覆盖。
 *
 * <p>默认装配需与 {@link Ddd4jCoreAutoConfiguration} 协同：上游 {@code DefaultWebFluxConfiguration}
 * 的 readiness controller 依赖 core 的 {@code RuntimeReadinessRegistry} Bean。
 */
class Ddd4jWebFluxAutoConfigurationTest {

    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jCoreAutoConfiguration.class, Ddd4jWebFluxAutoConfiguration.class));

    @Test
    void shouldLoadForReactiveApplication() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasBean("ddd4jWebFluxFilter");
            assertThat(context).hasBean("ddd4jWebHealthIndicator");
            assertThat(context).hasSingleBean(Ddd4jWebFluxFilter.class);
        });
    }

    @Test
    void shouldIsolateRequestContextForEachSubscription() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            WebFilter filter = context.getBean("ddd4jReactiveRequestContextFilter", WebFilter.class);
            ServerWebExchange first = MockServerWebExchange.from(MockServerHttpRequest.get("/first").build());
            ServerWebExchange second = MockServerWebExchange.from(MockServerHttpRequest.get("/second").build());
            List<ServerWebExchange> observed = new ArrayList<>();
            // 复用同一个读取操作，订阅时才可确定当前请求。
            Mono<ContextView> current = Mono.deferContextual(Mono::just);
            Mono<ServerWebExchange> exchangeReader = ReactiveRequestContextHolder.getExchange();
            Mono<ServerHttpRequest> requestReader = ReactiveRequestContextHolder.getRequest();
            Mono<ServerHttpResponse> responseReader = ReactiveRequestContextHolder.getResponse();
            WebFilterChain chain = exchange -> Mono.zip(current, exchangeReader, requestReader, responseReader)
                    .doOnNext(result -> {
                        ContextView values = result.getT1();
                        assertThat(values.<ServerWebExchange>get(ServerWebExchange.class)).isSameAs(exchange);
                        assertThat(values.<ServerHttpRequest>get(ServerHttpRequest.class)).isSameAs(exchange.getRequest());
                        assertThat(values.<ServerHttpResponse>get(ServerHttpResponse.class)).isSameAs(exchange.getResponse());
                        assertThat(result.getT2()).isSameAs(exchange);
                        assertThat(result.getT3()).isSameAs(exchange.getRequest());
                        assertThat(result.getT4()).isSameAs(exchange.getResponse());
                        observed.add(exchange);
                    }).then();

            Mono<Void> firstRequest = filter.filter(first, chain);
            firstRequest.then(filter.filter(second, chain)).then(firstRequest).block(Duration.ofSeconds(5));
            assertThat(observed).containsExactly(first, second, first);
        });
    }

    @Test
    void shouldBackOffWhenDisabled() {
        new ReactiveWebApplicationContextRunner()
                .withPropertyValues("ddd4j.web.webflux.enabled=false")
                .withConfiguration(AutoConfigurations.of(Ddd4jWebFluxAutoConfiguration.class))
                .run(context -> assertThat(context).doesNotHaveBean("ddd4jWebFluxFilter"));
    }

    @Test
    void shouldBackOffOutsideReactiveApplication() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(Ddd4jWebFluxAutoConfiguration.class))
                .run(context -> assertThat(context).doesNotHaveBean("ddd4jWebFluxFilter"));
    }

    @Test
    void shouldBackOffWhenReactiveClassMissing() {
        new ReactiveWebApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader(DispatcherHandler.class, DefaultWebFluxConfiguration.class))
                .withConfiguration(AutoConfigurations.of(Ddd4jWebFluxAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean("ddd4jWebFluxFilter");
                });
    }

    @Test
    void customObjectMapperShouldTakePrecedence() {
        runner.withUserConfiguration(CustomObjectMapperConfiguration.class)
                .run(context -> assertThat(context.getBean(ObjectMapper.class))
                        .isSameAs(context.getBean("customObjectMapper")));
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomObjectMapperConfiguration {

        @Bean
        ObjectMapper customObjectMapper() {
            return new ObjectMapper();
        }
    }
}
