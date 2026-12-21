package io.ddd4j.boot.sample;

import com.mongodb.MongoClientSettings;
import com.mongodb.connection.TransportSettings;
import com.mongodb.reactivestreams.client.MongoClient;
import java.util.Objects;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.boot.autoconfigure.mongo.MongoProperties;
import org.springframework.boot.autoconfigure.mongo.MongoReactiveAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;

/** 复用 Boot 的客户端工厂和同步配置提供的属性，替换调用旧驱动 API 的 Netty 配置器。 */
@Configuration(proxyBeanMethods = false)
class SampleMongoConfiguration {

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    MongoClientSettingsBuilderCustomizer nettyDriverCustomizer(ObjectProvider<MongoClientSettings> settings) {
        return builder -> {
            MongoClientSettings supplied = settings.getIfAvailable();
            if (Objects.isNull(supplied) || Objects.isNull(supplied.getTransportSettings())) {
                // 驱动为各自的客户端管理事件循环，随客户端一起关闭。
                builder.transportSettings(TransportSettings.nettyBuilder().build());
            }
        };
    }

    @Bean
    @ConditionalOnMissingBean(MongoClient.class)
    MongoClient reactiveStreamsMongoClient(
            MongoProperties properties, Environment environment,
            ObjectProvider<MongoClientSettingsBuilderCustomizer> customizers,
            ObjectProvider<MongoClientSettings> settings) {
        return new MongoReactiveAutoConfiguration()
                .reactiveStreamsMongoClient(properties, environment, customizers, settings);
    }
}
