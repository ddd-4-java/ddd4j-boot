package io.ddd4j.boot.data.external.config;

import io.ddd4j.boot.data.external.adapter.RedisTemplateRegionCache;
import io.ddd4j.data.external.ExternalProperties;
import io.ddd4j.data.external.region.*;
import io.ddd4j.data.external.weather.WeatherTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Objects;

/**
 * ddd4j 外部服务（地理位置/天气/行政区划）Spring Boot 自动配置。
 *
 * <p>从 {@code ddd4j-data-external} 迁入 boot 层。
 * 通用层仅保留纯 Java 的 Template 实现。
 *
 * <p>{@link ExternalProperties} 是上游零 Spring 依赖纯 POJO（不标注 {@code @ConfigurationProperties}），
 * 因此不能用 {@code @EnableConfigurationProperties}（启动期抛 "No ConfigurationProperties annotation found"），
 * 这里用 {@link Binder} 手动绑定。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@Configuration(proxyBeanMethods = false)
public class Ddd4jExternalAutoConfiguration {

    /**
     * 绑定区域查询等外部服务使用的配置。
     *
     * @param environment 当前应用的属性来源
     * @return 外部服务配置，未配置的字段保留默认值
     */
    @Bean
    @ConditionalOnMissingBean(ExternalProperties.class)
    public ExternalProperties externalProperties(Environment environment) {
        ExternalProperties properties = new ExternalProperties();
        Binder.get(environment).bind(ExternalProperties.PREFIX, Bindable.ofInstance(properties));
        return properties;
    }

    /**
     * 为区域查询选择缓存实现。没有 Redis 字符串模板时禁用缓存。
     *
     * @param redisTemplateProvider 可选的 Redis 字符串模板
     * @return 基于模板的区域缓存或不保存数据的空实现
     */
    @Bean
    @ConditionalOnMissingBean
    public RegionCache regionCache(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        StringRedisTemplate redisTemplate = redisTemplateProvider.getIfAvailable();
        if (Objects.isNull(redisTemplate)) {
            return RegionCache.none();
        }
        return new RedisTemplateRegionCache(redisTemplate);
    }

    /**
     * 在应用未提供 IP 归属地查询实现时注册空实现。
     *
     * @return 不执行实际查询的 IP 归属地模板
     */
    @Bean
    @ConditionalOnMissingBean
    public IpRegionTemplate ipRegionTemplate() {
        return IpRegionTemplate.none();
    }

    /**
     * 使用配置中的百度访问密钥创建区域查询模板。
     *
     * @param properties 包含百度访问密钥的外部服务配置
     * @param regionCache 缓存区域查询结果的端口
     * @return 百度区域查询模板
     */
    @Bean
    public BaiduRegionTemplate baiduRegionTemplate(ExternalProperties properties, RegionCache regionCache) {
        return new BaiduRegionTemplate(properties.getBaiduAk(), regionCache);
    }

    /**
     * 为太平洋网络的区域查询接入共享缓存。
     *
     * @param regionCache 缓存区域查询结果的端口
     * @return 太平洋网络区域查询模板
     */
    @Bean
    public PconlineRegionTemplate pconlineRegionTemplate(RegionCache regionCache) {
        return new PconlineRegionTemplate(regionCache);
    }

    /**
     * 将 IP 归属地查询和太平洋网络查询组合到一个区域查询入口。
     *
     * @param regionCache 缓存区域查询结果的端口
     * @param ipRegionTemplate IP 归属地查询模板
     * @param pconlineRegionTemplate 太平洋网络区域查询模板
     * @return 组合后的区域查询模板
     */
    @Bean
    public NestedRegionTemplate nestedRegionTemplate(RegionCache regionCache, IpRegionTemplate ipRegionTemplate,
                                                     PconlineRegionTemplate pconlineRegionTemplate) {
        return new NestedRegionTemplate(regionCache, ipRegionTemplate, pconlineRegionTemplate);
    }

    /**
     * 创建使用默认设置的天气查询入口。
     *
     * @return 天气查询模板
     */
    @Bean
    public WeatherTemplate weatherTemplate() {
        return new WeatherTemplate();
    }

}
