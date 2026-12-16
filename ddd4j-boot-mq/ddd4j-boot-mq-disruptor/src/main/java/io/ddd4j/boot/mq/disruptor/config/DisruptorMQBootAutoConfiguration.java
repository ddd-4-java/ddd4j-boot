package io.ddd4j.boot.mq.disruptor.config;

import io.ddd4j.mq.disruptor.DisruptorMQClient;
import io.ddd4j.mq.disruptor.DisruptorMQProperties;
import io.ddd4j.mq.spring.config.Ddd4jMQRegistrarConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** 按消息代理选择装配 DisruptorMQ 客户端。 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(DisruptorMQClient.class)
@ConditionalOnProperty(prefix = "ddd4j.mq", name = "broker", havingValue = "disruptor")
@Import(Ddd4jMQRegistrarConfiguration.class)
public class DisruptorMQBootAutoConfiguration {

    /** @return 供 Disruptor 客户端绑定的配置属性 */
    @Bean
    @ConditionalOnMissingBean
    @ConfigurationProperties(prefix = "ddd4j.mq.disruptor")
    public DisruptorMQProperties disruptorMQProperties() {
        return new DisruptorMQProperties();
    }

    /**
     * @param properties 已绑定的配置属性
     * @return 使用当前应用连接配置的 {@code DisruptorMQClient} 实例
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean
    public DisruptorMQClient disruptorMQClient(DisruptorMQProperties properties) {
        return new DisruptorMQClient(properties);
    }
}
