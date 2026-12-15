package io.ddd4j.boot.web.webflux;

import io.ddd4j.boot.core.Ddd4jCoreAutoConfiguration;
import io.ddd4j.cache.CacheKit;
import io.ddd4j.core.health.ReadinessContributor;
import io.ddd4j.core.health.ReadinessResult;
import io.ddd4j.web.core.error.WebStatusException;
import io.ddd4j.web.core.idempotency.ApplicationIdempotencyPolicy;
import io.ddd4j.web.core.idempotency.CacheIdempotencyGuard;
import io.ddd4j.web.core.idempotency.WebIdempotencyLifecycle;
import io.ddd4j.web.webflux.Ddd4jWebFluxFilter;
import io.ddd4j.web.webflux.Ddd4jWebFluxReadinessController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证请求进入真实拦截链后的业务幂等、就绪状态及容器资源归属。 */
class Ddd4jWebFluxLifecycleTest {

    private static final String CACHE = CacheIdempotencyGuard.DEFAULT_CACHE_NAME;
    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jCoreAutoConfiguration.class, Ddd4jWebFluxAutoConfiguration.class))
            .withPropertyValues("ddd4j.web.public-paths=/probe,/payment");

    @Test
    void withoutActuatorReadinessShouldStillBeAvailable() {
        runner.withClassLoader(new FilteredClassLoader("org.springframework.boot.health.contributor"))
                .run(context -> assertThat(context).hasNotFailed()
                        .doesNotHaveBean("ddd4jWebHealthIndicator")
                        .hasSingleBean(Ddd4jWebFluxReadinessController.class));
    }

    @Test
    void disabledWebShouldHaveNoSideEffects() {
        for (String key : new String[]{"ddd4j.enabled", "ddd4j.web.webflux.enabled"}) {
            runner.withPropertyValues(key + "=false").run(context -> {
                assertThat(context).hasNotFailed().doesNotHaveBean(Ddd4jWebFluxFilter.class)
                        .doesNotHaveBean(WebIdempotencyLifecycle.class);
                assertThat(CacheKit.getCache(CACHE)).isNull();
            });
        }
    }

    @Test
    void failuresPermitRetrySuccessRejectsDuplicatesAndPaymentUsesBusinessPolicy() {
        runner.withBean(ApplicationIdempotencyPolicy.class, () -> request -> "/payment".equals(request.path()))
                .run(context -> {
                    Ddd4jWebFluxFilter component = context.getBean(Ddd4jWebFluxFilter.class);
                    MockServerWebExchange failed = MockServerWebExchange.from(MockServerHttpRequest.post("/probe")
                            .header("Idempotency-Key", "order-1").build());
                    assertThatThrownBy(() -> component.filter(failed, request ->
                            Mono.error(new IllegalStateException("request failed"))).block(Duration.ofSeconds(5)))
                            .isInstanceOf(IllegalStateException.class).hasMessage("request failed");
                    post(component, "/probe", 200);
                    assertThatThrownBy(() -> post(component, "/probe", 200))
                            .isInstanceOfSatisfying(WebStatusException.class,
                                    conflict -> assertThat(conflict.getStatus()).isEqualTo(409));
                    post(component, "/payment", 200);
                    post(component, "/payment", 200);
                });
        assertThat(CacheKit.getCache(CACHE)).isNull();
    }

    @Test
    void sharedCacheSurvivesFirstCloseAndIsReleasedOnLastCloseOrFailure() {
        runner.run(first -> runner.run(second -> {
            Object cache = CacheKit.getCache(CACHE);
            assertThat(cache).isNotNull();
            first.close();
            assertThat(CacheKit.getCache(CACHE)).isSameAs(cache);
            post(second.getBean(Ddd4jWebFluxFilter.class), "/probe", 200);
        }));
        assertThat(CacheKit.getCache(CACHE)).isNull();
        runner.withBean(SmartInitializingSingleton.class, () -> () -> {
            throw new IllegalStateException("startup failed");
        }).run(context -> assertThat(context).hasFailed());
        assertThat(CacheKit.getCache(CACHE)).isNull();
    }

    @Test
    void userLifecycleShouldPreventDefaultCacheCreation() {
        WebIdempotencyLifecycle custom = new WebIdempotencyLifecycle(new CacheIdempotencyGuard("test-cache"));
        runner.withBean(WebIdempotencyLifecycle.class, () -> custom).run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(WebIdempotencyLifecycle.class);
            assertThat(context.getBean(WebIdempotencyLifecycle.class)).isSameAs(custom);
            assertThat(CacheKit.getCache(CACHE)).isNull();
        });
    }

    @Test
    void readinessEndpointAndActuatorMustReflectTheLiveRegistry() {
        AtomicBoolean healthy = new AtomicBoolean();
        runner.withBean(ReadinessContributor.class, () -> () -> healthy.get()
                ? ReadinessResult.ready("orders") : ReadinessResult.unavailable("orders", "internal detail"))
                .run(context -> {
                    HealthIndicator indicator = context.getBean("ddd4jWebHealthIndicator", HealthIndicator.class);
                    Ddd4jWebFluxReadinessController controller = context.getBean(Ddd4jWebFluxReadinessController.class);
                    assertThat(indicator.health().getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
                    assertThat(indicator.health().getDetails().toString()).doesNotContain("internal detail");
                    assertThat(controller.readiness().block(Duration.ofSeconds(5)).getStatusCode().value()).isEqualTo(503);
                    healthy.set(true);
                    assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
                    assertThat(controller.readiness().block(Duration.ofSeconds(5)).getStatusCode().value()).isEqualTo(200);
                });
    }

    private static void post(Ddd4jWebFluxFilter component, String path, int status) throws Exception {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.post(path)
                .header("Idempotency-Key", "order-1").build());
        component.filter(exchange, request -> {
            request.getResponse().setStatusCode(HttpStatus.valueOf(status));
            return Mono.empty();
        }).block(Duration.ofSeconds(5));
        assertThat(exchange.getResponse().getStatusCode().value()).isEqualTo(status);
    }
}
