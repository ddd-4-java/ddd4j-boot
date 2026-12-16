package io.ddd4j.boot.qlexpress;

import io.ddd4j.boot.qlexpress.rule.RuleCache;
import io.ddd4j.boot.qlexpress.rule.RuleRepository;
import io.ddd4j.boot.qlexpress.rule.RuleService;
import io.ddd4j.boot.qlexpress.rule.support.InMemoryRuleCache;
import io.ddd4j.boot.qlexpress.rule.support.InMemoryRuleRepository;
import io.ddd4j.boot.qlexpress.rule.support.SpringCacheRuleCache;
import io.ddd4j.extension.qlexpress.QLExpress;
import io.ddd4j.extension.qlexpress.QLExpressEngine;
import io.ddd4j.extension.qlexpress.QLExpressEngineBuilder;
import io.ddd4j.extension.qlexpress.function.NamedQLFunction;
import io.ddd4j.extension.qlexpress.model.QLExpressExecutionOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;

import java.util.Objects;

/**
 * QLExpress 工具引擎与可选规则管理能力的 Spring Boot 自动配置。
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(QLExpress.class)
@ConditionalOnProperty(prefix = QLExpressProperties.PREFIX, name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(QLExpressProperties.class)
public class Ddd4jQLExpressBootAutoConfiguration {

    /**
     * @param properties 已绑定的配置属性
     * @param functionProvider 可用的自定义函数来源
     * @return 采用当前选项和自定义函数的表达式引擎
     */
    @Bean
    @ConditionalOnMissingBean(QLExpressEngine.class)
    public QLExpressEngine qlExpressEngine(QLExpressProperties properties,
                                           ObjectProvider<NamedQLFunction> functionProvider) {
        QLExpressExecutionOptions executionOptions = QLExpressExecutionOptions.builder()
                .timeoutMillis(properties.getTimeoutMillis())
                .cache(properties.isCache())
                .precise(properties.isPrecise())
                .avoidNullPointer(properties.isAvoidNullPointer())
                .maxArrayLength(properties.getMaxArrayLength())
                .traceExpression(properties.isTraceExpression())
                .build();

        QLExpressEngineBuilder builder = QLExpress.builder()
                .builtInFunctions(properties.isBuiltInFunctions())
                .allowPrivateAccess(properties.isAllowPrivateAccess())
                .traceExpression(properties.isTraceExpression())
                .defaultExecutionOptions(executionOptions);
        functionProvider.orderedStream().forEach(builder::function);
        return builder.build();
    }

    /** @return 默认的规则仓储 */
    @Bean
    @ConditionalOnMissingBean(RuleRepository.class)
    @ConditionalOnProperty(prefix = QLExpressProperties.PREFIX + ".rules", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    public RuleRepository ruleRepository() {
        return new InMemoryRuleRepository();
    }

    /**
     * @param properties 已绑定的配置属性
     * @param cacheManagerProvider 可选的缓存管理器来源
     * @return 按应用配置选择的规则缓存
     */
    @Bean
    @ConditionalOnMissingBean(RuleCache.class)
    @ConditionalOnProperty(prefix = QLExpressProperties.PREFIX + ".rules", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    public RuleCache ruleCache(QLExpressProperties properties,
                               ObjectProvider<CacheManager> cacheManagerProvider) {
        CacheManager cacheManager = cacheManagerProvider.getIfAvailable();
        if (Objects.nonNull(cacheManager)) {
            Cache cache = cacheManager.getCache(properties.getRules().getCacheName());
            if (Objects.nonNull(cache)) {
                return new SpringCacheRuleCache(cache);
            }
        }
        return new InMemoryRuleCache();
    }

    /**
     * @param repository 规则持久化仓储
     * @param cache 存放规则定义的缓存
     * @param engine 表达式校验与执行引擎
     * @param eventPublisher 规则变更事件发布器
     * @return 负责校验、存储和执行规则的服务
     */
    @Bean
    @ConditionalOnMissingBean(RuleService.class)
    @ConditionalOnProperty(prefix = QLExpressProperties.PREFIX + ".rules", name = "enabled",
            havingValue = "true", matchIfMissing = true)
    public RuleService ruleService(RuleRepository repository,
                                   RuleCache cache,
                                   QLExpressEngine engine,
                                   ApplicationEventPublisher eventPublisher) {
        return new RuleService(repository, cache, engine, eventPublisher);
    }
}
