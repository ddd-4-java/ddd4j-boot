package io.ddd4j.boot.web.webmvc;

import io.ddd4j.boot.cache.LocalCasCacheLease;
import io.ddd4j.boot.core.Ddd4jCoreAutoConfiguration;
import io.ddd4j.core.BaseCoreProperties;
import io.ddd4j.core.ProfileManager;
import io.ddd4j.core.constant.Constants;
import io.ddd4j.core.health.RuntimeReadinessRegistry;
import io.ddd4j.web.core.auth.AuthenticationMode;
import io.ddd4j.web.core.auth.BearerSubjectAuthenticator;
import io.ddd4j.web.core.auth.PathWebAccessPolicy;
import io.ddd4j.web.core.auth.WebAccessPolicy;
import io.ddd4j.web.core.context.ClientIpResolver;
import io.ddd4j.web.core.context.RequestIdGenerator;
import io.ddd4j.web.core.context.WebRequestContextFactory;
import io.ddd4j.web.core.context.WebRequestLifecycle;
import io.ddd4j.web.core.error.DefaultWebExceptionTranslator;
import io.ddd4j.web.core.error.WebExceptionTranslator;
import io.ddd4j.web.core.health.ReadinessEndpoint;
import io.ddd4j.web.core.idempotency.ApplicationIdempotencyPolicy;
import io.ddd4j.web.core.idempotency.CacheIdempotencyGuard;
import io.ddd4j.web.core.idempotency.WebIdempotencyLifecycle;
import io.ddd4j.web.webmvc.Ddd4jWebMvcExceptionHandler;
import io.ddd4j.web.webmvc.Ddd4jWebMvcInterceptor;
import io.ddd4j.web.webmvc.Ddd4jWebMvcReadinessController;
import io.ddd4j.web.webmvc.DefaultMessageSourceConfiguration;
import io.ddd4j.web.webmvc.DefaultSequenceConfiguration;
import io.ddd4j.web.webmvc.DefaultWebMvcConfigurer;
import io.ddd4j.web.webmvc.config.BaseWebConfig;
import io.ddd4j.web.webmvc.config.LocalResourceProperteis;
import io.ddd4j.web.webmvc.config.SequenceProperties;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.config.annotation.DefaultServletHandlerConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * ddd4j WebMVC 的 Spring Boot 条件装配入口。
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigureAfter(Ddd4jCoreAutoConfiguration.class)
@ConditionalOnProperty(name = {"ddd4j.enabled", "ddd4j.web.mvc.enabled"}, havingValue = "true", matchIfMissing = true)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({DispatcherServlet.class, Ddd4jWebMvcInterceptor.class})
@EnableConfigurationProperties(Ddd4jWebMvcProperties.class)
@Import({DefaultMessageSourceConfiguration.class, DefaultSequenceConfiguration.class,
        BaseWebConfig.class})
public class Ddd4jWebMvcAutoConfiguration implements DisposableBean {

    private LocalCasCacheLease lease;

    /**
     * Creates the base core properties.
     *
     * @return the base core properties
     */
    @Bean
    @ConditionalOnMissingBean
    public BaseCoreProperties baseCoreProperties() {
        return new BaseCoreProperties();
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

    /**
     * Boot 已提供 RequestContextFilter、LocaleResolver 与 MVC Validator；此处只装配 ddd4j 的
     * 请求生命周期、鉴权和幂等基础设施，避免覆盖 Spring Boot 的同名 Bean。
     *
     * @param environment Spring 环境提供当前生效的配置集
     * @return 随环境读取配置集的管理器
     */
    /**
     * Creates the profile manager from the application environment.
     *
     * @param environment the application environment
     * @return the profile manager
     */
    @Bean
    @ConditionalOnMissingBean
    public ProfileManager profileManager(Environment environment) {
        return new ProfileManager(environment::getActiveProfiles);
    }

    /**
     * Creates the locale change interceptor.
     *
     * @return the locale change interceptor
     */
    @Bean
    @ConditionalOnMissingBean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName(Constants.LANG_PARAM_NAME);
        return interceptor;
    }

    /**
     * Creates the bearer subject authenticator.
     *
     * @return the bearer subject authenticator
     */
    @Bean
    @ConditionalOnMissingBean
    public BearerSubjectAuthenticator bearerSubjectAuthenticator() {
        return new BearerSubjectAuthenticator();
    }

    /**
     * Creates the default web exception translator.
     *
     * @return the web exception translator
     */
    @Bean
    @ConditionalOnMissingBean
    public WebExceptionTranslator webExceptionTranslator() {
        return new DefaultWebExceptionTranslator();
    }

    /**
     * Creates the MVC exception handler.
     *
     * @param exceptionTranslator the web exception translator
     * @return the MVC exception handler
     */
    @Bean
    @ConditionalOnMissingBean
    public Ddd4jWebMvcExceptionHandler ddd4jWebMvcExceptionHandler(WebExceptionTranslator exceptionTranslator) {
        return new Ddd4jWebMvcExceptionHandler(exceptionTranslator);
    }

    /**
     * Creates the web access policy.
     *
     * @param environment the application environment
     * @return the web access policy
     */
    @Bean
    @ConditionalOnMissingBean
    public WebAccessPolicy webAccessPolicy(Environment environment) {
        String[] publicPaths = environment.getProperty("ddd4j.web.public-paths", String[].class,
                new String[]{"/health", "/health/readiness", "/health/liveness", ReadinessEndpoint.PATH, "/assets/**", "/webjars/**"});
        return new PathWebAccessPolicy(Arrays.asList(publicPaths), AuthenticationMode.REQUIRED);
    }

    /**
     * Creates the web request context factory.
     *
     * @param environment the application environment
     * @return the web request context factory
     */
    @Bean
    @ConditionalOnMissingBean
    public WebRequestContextFactory webRequestContextFactory(Environment environment) {
        boolean trustForwardedHeaders = environment.getProperty("ddd4j.web.trust-forwarded-headers", Boolean.class,
                false);
        ClientIpResolver clientIpResolver = trustForwardedHeaders
                ? ClientIpResolver.trustedProxy() : ClientIpResolver.remoteAddressOnly();
        return new WebRequestContextFactory(RequestIdGenerator.uuid(), clientIpResolver);
    }

    /**
     * Creates the web request lifecycle.
     *
     * @param authenticator the bearer subject authenticator
     * @param accessPolicy the web access policy
     * @return the web request lifecycle
     */
    @Bean
    @ConditionalOnMissingBean
    public WebRequestLifecycle webRequestLifecycle(BearerSubjectAuthenticator authenticator,
                                                   WebAccessPolicy accessPolicy) {
        return new WebRequestLifecycle(authenticator, accessPolicy);
    }

    /**
     * 业务声明的幂等策略优先，其余路由使用同名缓存上的 CAS 租约。
     *
     * @param policies 应用声明的业务幂等策略
     * @return 持有本地租约的请求生命周期
     */
    @Bean
    @ConditionalOnMissingBean
    public WebIdempotencyLifecycle webIdempotencyLifecycle(List<ApplicationIdempotencyPolicy> policies) {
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

    /**
     * Creates the MVC interceptor.
     *
     * @param contextFactory the request context factory
     * @param requestLifecycle the request lifecycle
     * @param idempotencyLifecycle the idempotency lifecycle
     * @return the MVC interceptor
     */
    @Bean
    @ConditionalOnMissingBean
    public Ddd4jWebMvcInterceptor ddd4jWebMvcInterceptor(WebRequestContextFactory contextFactory,
                                                         WebRequestLifecycle requestLifecycle,
                                                         WebIdempotencyLifecycle idempotencyLifecycle) {
        return new Ddd4jWebMvcInterceptor(contextFactory, requestLifecycle, idempotencyLifecycle);
    }

    /**
     * Creates the default MVC configurer.
     *
     * @param localResourceProperteis the local resource properties
     * @param localeChangeInterceptor the locale change interceptor
     * @param ddd4jWebMvcInterceptor the MVC interceptor
     * @return the default MVC configurer
     */
    @Bean
    @ConditionalOnMissingBean
    public DefaultWebMvcConfigurer defaultWebMvcConfigurer(LocalResourceProperteis localResourceProperteis,
                                                           LocaleChangeInterceptor localeChangeInterceptor,
                                                           Ddd4jWebMvcInterceptor ddd4jWebMvcInterceptor) {
        return new DefaultWebMvcConfigurer(localResourceProperteis, localeChangeInterceptor, ddd4jWebMvcInterceptor) {
            @Override
            public void configureDefaultServletHandling(DefaultServletHandlerConfigurer configurer) {
                // 默认 Servlet 由 Boot 的嵌入式容器选择是否注册，静态资源沿用父类的资源映射。
            }
        };
    }

    /**
     * 即使不引入 Actuator，也提供与 WebFlux 一致的就绪检查端点。
     *
     * @param registry 当前应用的就绪检查注册表
     * @return MVC 就绪控制器
     */
    @Bean
    @ConditionalOnBean(RuntimeReadinessRegistry.class)
    @ConditionalOnMissingBean
    public Ddd4jWebMvcReadinessController ddd4jWebMvcReadinessController(RuntimeReadinessRegistry registry) {
        return new Ddd4jWebMvcReadinessController(registry);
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
                return health.withDetail("runtime", "spring-webmvc").build();
            };
        }
    }
}
