package io.ddd4j.boot.web.webflux;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.boot.cache.LocalCasCacheLease;
import io.ddd4j.boot.core.Ddd4jCoreAutoConfiguration;
import io.ddd4j.core.health.RuntimeReadinessRegistry;
import io.ddd4j.web.core.idempotency.ApplicationIdempotencyPolicy;
import io.ddd4j.web.core.idempotency.CacheIdempotencyGuard;
import io.ddd4j.web.core.idempotency.WebIdempotencyLifecycle;
import io.ddd4j.web.webflux.DefaultMessageSourceConfiguration;
import io.ddd4j.web.webflux.DefaultSequenceConfiguration;
import io.ddd4j.web.webflux.DefaultWebFluxConfiguration;
import io.ddd4j.web.webflux.config.LocalResourceProperteis;
import io.ddd4j.web.webflux.config.SequenceProperties;
import io.ddd4j.web.webflux.error.GlobalErrorAttributes;
import io.ddd4j.web.webflux.error.GlobalErrorWebExceptionHandler;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.web.reactive.DispatcherHandler;
import org.springframework.web.server.i18n.LocaleContextResolver;
import io.ddd4j.web.core.auth.WebAccessPolicy;

import java.util.List;
import java.util.Objects;

/**
 * ddd4j WebFlux 的 Spring Boot 条件装配入口。
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigureAfter(Ddd4jCoreAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@ConditionalOnClass({DispatcherHandler.class, DefaultWebFluxConfiguration.class})
@ConditionalOnProperty(name = {"ddd4j.enabled", "ddd4j.web.webflux.enabled"},
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(Ddd4jWebFluxProperties.class)
@Import({DefaultMessageSourceConfiguration.class, DefaultSequenceConfiguration.class,
        GlobalErrorAttributes.class, GlobalErrorWebExceptionHandler.class})
public class Ddd4jWebFluxAutoConfiguration {

    /**
     * Creates the JSON object mapper.
     *
     * @return the JSON object mapper
     */
    @Bean
    @ConditionalOnMissingBean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    /**
     * Creates the local resource properties.
     *
     * @return the local resource properties
     */
    @Bean
    @ConditionalOnMissingBean
    public LocalResourceProperteis localResourceProperteis() {
        return new LocalResourceProperteis();
    }

    /**
     * Creates the sequence properties.
     *
     * @return the sequence properties
     */
    @Bean
    @ConditionalOnMissingBean
    public SequenceProperties sequenceProperties() {
        return new SequenceProperties();
    }

    /** 复用上游过滤器与就绪端点，只为默认幂等生命周期增补宿主策略和缓存所有权。 */
    @Configuration(proxyBeanMethods = false)
    static class BootWebFluxConfiguration extends DefaultWebFluxConfiguration implements DisposableBean {

        private final List<ApplicationIdempotencyPolicy> policies;
        private LocalCasCacheLease lease;

        BootWebFluxConfiguration(List<ApplicationIdempotencyPolicy> policies) {
            this.policies = policies;
        }

        /** Boot 和宿主可能都提供此保留名称，已有解析器优先。 */
        @Override
        @Bean
        @ConditionalOnMissingBean(name = "localeContextResolver")
        public LocaleContextResolver localeContextResolver() {
            return super.localeContextResolver();
        }

        @Override
        @Bean
        @ConditionalOnMissingBean(WebAccessPolicy.class)
        public WebAccessPolicy webAccessPolicy(Environment environment) {
            return super.webAccessPolicy(environment);
        }

        @Override
        @Bean
        @ConditionalOnMissingBean
        public WebIdempotencyLifecycle webIdempotencyLifecycle() {
            lease = LocalCasCacheLease.acquire(CacheIdempotencyGuard.DEFAULT_CACHE_NAME,
                    WebIdempotencyLifecycle.DEFAULT_TTL.getSeconds());
            return new WebIdempotencyLifecycle(new CacheIdempotencyGuard(), WebIdempotencyLifecycle.DEFAULT_TTL, policies);
        }

        @Override
        public void destroy() {
            if (Objects.nonNull(lease)) {
                lease.close();
            }
        }
    }

    /** 将可选 Actuator 的所有类型引用隔离到条件配置中。 */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(HealthIndicator.class)
    static class ActuatorConfiguration {

        @Bean("ddd4jWebHealthIndicator")
        @ConditionalOnMissingBean(name = "ddd4jWebHealthIndicator")
        HealthIndicator ddd4jWebHealthIndicator(ObjectProvider<RuntimeReadinessRegistry> registries) {
            return () -> {
                RuntimeReadinessRegistry registry = registries.getIfAvailable();
                if (Objects.isNull(registry)) {
                    return Health.unknown().build();
                }
                Health.Builder health = registry.readiness().ready() ? Health.up() : Health.outOfService();
                return health.withDetail("runtime", "spring-webflux").build();
            };
        }
    }
}
