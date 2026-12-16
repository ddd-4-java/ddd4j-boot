package io.ddd4j.boot.mq.sqs;

import io.ddd4j.mq.spring.config.Ddd4jMQRegistrarConfiguration;
import io.ddd4j.mq.sqs.SqsMQClient;
import io.ddd4j.mq.sqs.SqsProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** 按消息代理选择装配 SqsMQ 客户端。 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(SqsMQClient.class)
@ConditionalOnProperty(prefix = "ddd4j.mq", name = "broker", havingValue = "sqs")
@Import(Ddd4jMQRegistrarConfiguration.class)
public class SqsMQBootAutoConfiguration {

    /** @return 供 Sqs 客户端绑定的配置属性 */
    @Bean
    @ConditionalOnMissingBean
    @ConfigurationProperties("ddd4j.mq.sqs")
    public SqsProperties sqsProperties() {
        return new SqsProperties();
    }

    /**
     * @param properties 已绑定的配置属性
     * @return 使用当前应用连接配置的 {@code SqsMQClient} 实例
     */
    @Bean
    @ConditionalOnMissingBean
    public SqsMQClient sqsMQClient(SqsProperties properties) {
        return new SqsMQClient(properties);
    }
}