package io.ddd4j.boot.web.webmvc;

import io.ddd4j.boot.core.Ddd4jCoreAutoConfiguration;
import io.ddd4j.cache.CacheKit;
import io.ddd4j.core.health.ReadinessContributor;
import io.ddd4j.core.health.ReadinessResult;
import io.ddd4j.web.core.error.WebStatusException;
import io.ddd4j.web.core.idempotency.ApplicationIdempotencyPolicy;
import io.ddd4j.web.core.idempotency.CacheIdempotencyGuard;
import io.ddd4j.web.core.idempotency.WebIdempotencyLifecycle;
import io.ddd4j.web.webmvc.Ddd4jWebMvcInterceptor;
import io.ddd4j.web.webmvc.Ddd4jWebMvcReadinessController;
import io.ddd4j.web.webmvc.DefaultWebMvcConfigurer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.springframework.web.servlet.config.annotation.DefaultServletHandlerConfigurer;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 验证请求进入真实拦截链后的业务幂等、就绪状态及容器资源归属。 */
class Ddd4jWebMvcLifecycleTest {

    private static final String CACHE = CacheIdempotencyGuard.DEFAULT_CACHE_NAME;
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jCoreAutoConfiguration.class, Ddd4jWebMvcAutoConfiguration.class))
            .withPropertyValues("ddd4j.web.public-paths=/probe,/payment");

    @Test
    void embeddedServerWithoutDefaultServletShouldKeepResourceMappings() {
        runner.run(context -> {
            MockServletContext servlet = new MockServletContext();
            servlet.unregisterNamedDispatcher(servlet.getDefaultServletName());
            DefaultWebMvcConfigurer configurer = context.getBean(DefaultWebMvcConfigurer.class);
            configurer.configureDefaultServletHandling(new DefaultServletHandlerConfigurer(servlet));
            ResourceHandlerRegistry resources = new ResourceHandlerRegistry(context, servlet);
            configurer.addResourceHandlers(resources);
            assertThat(resources.hasMappingForPattern("/assets/**")).isTrue();
        });
    }

    @Test
    void withoutActuatorReadinessShouldStillBeAvailable() {
        runner.withClassLoader(new FilteredClassLoader("org.springframework.boot.health.contributor"))
                .run(context -> assertThat(context).hasNotFailed()
                        .doesNotHaveBean("ddd4jWebHealthIndicator")
                        .hasSingleBean(Ddd4jWebMvcReadinessController.class));
    }

    @Test
    void disabledWebShouldHaveNoSideEffects() {
        for (String key : new String[]{"ddd4j.enabled", "ddd4j.web.mvc.enabled"}) {
            runner.withPropertyValues(key + "=false").run(context -> {
                assertThat(context).hasNotFailed().doesNotHaveBean(Ddd4jWebMvcInterceptor.class)
                        .doesNotHaveBean(WebIdempotencyLifecycle.class);
                assertThat(CacheKit.getCache(CACHE)).isNull();
            });
        }
    }

    @Test
    void failuresPermitRetrySuccessRejectsDuplicatesAndPaymentUsesBusinessPolicy() {
        runner.withBean(ApplicationIdempotencyPolicy.class, () -> request -> "/payment".equals(request.path()))
                .run(context -> {
                    Ddd4jWebMvcInterceptor component = context.getBean(Ddd4jWebMvcInterceptor.class);
                    post(component, "/probe", 500);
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
            post(second.getBean(Ddd4jWebMvcInterceptor.class), "/probe", 200);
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
                    Ddd4jWebMvcReadinessController controller = context.getBean(Ddd4jWebMvcReadinessController.class);
                    assertThat(indicator.health().getStatus()).isEqualTo(Status.OUT_OF_SERVICE);
                    assertThat(indicator.health().getDetails().toString()).doesNotContain("internal detail");
                    assertThat(controller.readiness().getStatusCode().value()).isEqualTo(503);
                    healthy.set(true);
                    assertThat(indicator.health().getStatus()).isEqualTo(Status.UP);
                    assertThat(controller.readiness().getStatusCode().value()).isEqualTo(200);
                });
    }

    private static void post(Ddd4jWebMvcInterceptor component, String path, int status) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", path);
        request.addHeader("Idempotency-Key", "order-1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        Object handler = new Object();
        assertThat(component.preHandle(request, response, handler)).isTrue();
        response.setStatus(status);
        component.afterCompletion(request, response, handler, null);
    }
}
