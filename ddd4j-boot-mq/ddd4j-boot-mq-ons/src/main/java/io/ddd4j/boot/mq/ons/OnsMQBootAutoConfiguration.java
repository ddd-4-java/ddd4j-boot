package io.ddd4j.boot.mq.ons;

import io.ddd4j.mq.ons.OnsMQClient;
import io.ddd4j.mq.ons.OnsProperties;
import io.ddd4j.mq.spring.config.Ddd4jMQRegistrarConfiguration;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** 按消息代理选择装配 OnsMQ 客户端。 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(OnsMQClient.class)
@ConditionalOnProperty(prefix = "ddd4j.mq", name = "broker", havingValue = "ons")
@Import(Ddd4jMQRegistrarConfiguration.class)
public class OnsMQBootAutoConfiguration {

    /** @return 供 Ons 客户端绑定的配置属性 */
    @Bean
    @ConditionalOnMissingBean
    @ConfigurationProperties("ddd4j.mq.ons")
    public OnsProperties onsProperties() {
        return new OnsProperties();
    }

    /**
     * @param properties 已绑定的配置属性
     * @return 使用当前应用连接配置的 {@code OnsMQClient} 实例
     */
    @Bean
    @ConditionalOnMissingBean
    public OnsMQClient onsMQClient(OnsProperties properties) {
        return new OnsMQClient(properties);
    }
}