package io.ddd4j.boot.data.external.config;

import cn.hutool.core.util.IdUtil;
import io.ddd4j.data.external.SequenceProperties;
import io.ddd4j.data.external.sequence.GlobalSequence;
import io.ddd4j.kit.lang.IdKit;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.Objects;

/**
 * ddd4j 全局序列号（雪花算法 + Redis）Spring Boot 自动配置。
 *
 * <p>从 {@code ddd4j-data-external} 迁入 boot 层。
 *
 * <p>{@link SequenceProperties} 是上游零 Spring 依赖纯 POJO（不标注 {@code @ConfigurationProperties}），
 * 因此不能用 {@code @EnableConfigurationProperties}（启动期抛 "No ConfigurationProperties annotation found"），
 * 这里用 {@link Binder} 手动绑定。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@Configuration(proxyBeanMethods = false)
public class Ddd4jGlobalSequenceAutoConfiguration {

    private GlobalSequence globalSequence;

    /**
     * 绑定全局序列生成器的节点标识、时钟及序列配置。
     *
     * @param environment 当前应用的属性来源
     * @return 全局序列配置，未配置的字段保留默认值
     */
    @Bean
    @ConditionalOnMissingBean(SequenceProperties.class)
    public SequenceProperties sequenceProperties(Environment environment) {
        SequenceProperties properties = new SequenceProperties();
        Binder.get(environment).bind(SequenceProperties.PREFIX, Bindable.ofInstance(properties));
        return properties;
    }

    /**
     * 创建由当前配置类管理生命周期的全局序列生成器。
     * 未指定工作节点时，取本机 IP 地址末段的低五位作为节点标识。
     *
     * @param properties 节点标识、时钟及序列配置
     * @return 容器关闭时随之停止的全局序列生成器
     */
    @Bean
    public GlobalSequence globalSequence(SequenceProperties properties) {
        long workerId = Objects.isNull(properties.getWorkerId()) ? 0x0000001F & IdKit.getLastIPAddress() : properties.getWorkerId();
        long dataCenterId = Objects.isNull(properties.getDataCenterId()) ? 0L : properties.getDataCenterId();
        long timeOffset = Objects.isNull(properties.getTimeOffset()) ? 5L : properties.getTimeOffset();
        long randomSequenceLimit = Objects.isNull(properties.getRandomSequenceLimit()) ? 0L : properties.getRandomSequenceLimit();
        this.globalSequence = new GlobalSequence(
                workerId,
                dataCenterId,
                properties.isUseSystemClock(),
                timeOffset,
                randomSequenceLimit
        );
        return this.globalSequence;
    }

    /**
     * 容器销毁时关闭已创建的全局序列生成器。
     */
    @PreDestroy
    public void destroy() {
        if (Objects.nonNull(globalSequence)) {
            globalSequence.shutdown();
        }
    }

    /**
     * 根据运行环境推导数据中心和工作节点标识，获取雪花 ID 生成器。
     *
     * @return 使用推导出的节点标识的雪花 ID 生成器
     */
    @Bean
    public cn.hutool.core.lang.Snowflake snowflakeIdGenerator() {
        long datacenterId = IdUtil.getDataCenterId(31);
        long workerId = IdUtil.getWorkerId(datacenterId, 31);
        return IdKit.getSnowflake(workerId, datacenterId);
    }

}
