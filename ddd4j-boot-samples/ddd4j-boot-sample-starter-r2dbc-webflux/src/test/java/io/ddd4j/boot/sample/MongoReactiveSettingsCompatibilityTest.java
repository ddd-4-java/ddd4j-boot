package io.ddd4j.boot.sample;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.connection.TransportSettings;
import io.ddd4j.boot.sample.repository.MyEventRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoReactiveDataAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.repository.config.EnableReactiveMongoRepositories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** 用真实的 Boot 配置器和仓储工厂检查 MongoDB 驱动是否兼容，客户端不连接数据库。 */
class MongoReactiveSettingsCompatibilityTest {

    @Configuration(proxyBeanMethods = false)
    @EnableReactiveMongoRepositories(basePackageClasses = MyEventRepository.class)
    static class Repositories {
    }

    @Test
    void configuresSyncAndReactiveMongoWithoutNetworkAccess() {
        new ApplicationContextRunner()
                .withUserConfiguration(Repositories.class, SampleMongoConfiguration.class)
                .withConfiguration(AutoConfigurations.of(MongoAutoConfiguration.class,
                        MongoDataAutoConfiguration.class,
                        MongoReactiveDataAutoConfiguration.class))
                .withPropertyValues("spring.data.mongodb.database=sample")
                .withBean("syncClient", MongoClient.class, () -> mock(MongoClient.class))
                .withBean("reactiveClient", com.mongodb.reactivestreams.client.MongoClient.class,
                        () -> mock(com.mongodb.reactivestreams.client.MongoClient.class))
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(MongoTemplate.class)
                            .hasSingleBean(ReactiveMongoTemplate.class).hasSingleBean(MyEventRepository.class);
                    MongoClientSettings.Builder builder = MongoClientSettings.builder();
                    context.getBeanProvider(MongoClientSettingsBuilderCustomizer.class)
                            .orderedStream().forEach(customizer -> customizer.customize(builder));
                    assertThat(builder.build().getTransportSettings()).isNotNull();
                });
    }

    @Test
    void keepsExplicitTransportAndCreatesBothClients() {
        TransportSettings transport = TransportSettings.nettyBuilder().build();
        MongoClientSettings supplied = MongoClientSettings.builder()
                .applyConnectionString(new ConnectionString("mongodb://127.0.0.1:1/sample"))
                .transportSettings(transport).build();
        new ApplicationContextRunner()
                .withUserConfiguration(SampleMongoConfiguration.class)
                .withConfiguration(AutoConfigurations.of(MongoAutoConfiguration.class))
                .withBean(MongoClientSettings.class, () -> supplied)
                .withPropertyValues("spring.data.mongodb.uri=mongodb://127.0.0.1:1/sample")
                .run(context -> {
                    assertThat(context).hasNotFailed().hasSingleBean(MongoClient.class)
                            .hasSingleBean(com.mongodb.reactivestreams.client.MongoClient.class);
                    MongoClientSettings.Builder builder = MongoClientSettings.builder(supplied);
                    context.getBean("nettyDriverCustomizer", MongoClientSettingsBuilderCustomizer.class)
                            .customize(builder);
                    assertThat(builder.build().getTransportSettings()).isSameAs(transport);
                });
    }
}
