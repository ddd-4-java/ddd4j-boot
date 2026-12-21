package io.ddd4j.boot.sample;

import com.mongodb.ConnectionString;
import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.connection.TransportSettings;
import io.ddd4j.boot.sample.repository.MyEventRepository;
import io.ddd4j.boot.sample.setup.config.SecurityConfig;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.data.mongo.MongoDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.mongo.MongoReactiveDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.r2dbc.R2dbcDataAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration;
import org.springframework.boot.autoconfigure.data.redis.RedisReactiveAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoAutoConfiguration;
import org.springframework.boot.autoconfigure.mongo.MongoClientSettingsBuilderCustomizer;
import org.springframework.boot.autoconfigure.r2dbc.R2dbcAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.ReactiveMongoTemplate;
import org.springframework.data.mongodb.repository.config.EnableReactiveMongoRepositories;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.WebFilterChainProxy;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** 使用示例的安全配置和数据组件，隔离数据库连接，不执行示例的集合初始化。 */
class MongoReactiveSettingsCompatibilityTest {

    @Configuration(proxyBeanMethods = false)
    @EnableReactiveMongoRepositories(basePackageClasses = MyEventRepository.class)
    static class Repositories {
    }

    @Test
    void configuresSyncAndReactiveMongoWithoutNetworkAccess() {
        ConnectionFactory connections = mock(ConnectionFactory.class);
        when(connections.getMetadata()).thenReturn(() -> "PostgreSQL");
        new ApplicationContextRunner()
                .withUserConfiguration(Repositories.class, SecurityConfig.class, SampleMongoConfiguration.class)
                .withConfiguration(AutoConfigurations.of(
                        MongoAutoConfiguration.class,
                        MongoDataAutoConfiguration.class, MongoReactiveDataAutoConfiguration.class,
                        R2dbcAutoConfiguration.class, R2dbcDataAutoConfiguration.class,
                        RedisAutoConfiguration.class, RedisReactiveAutoConfiguration.class))
                .withPropertyValues("spring.data.mongodb.database=sample")
                .withBean("syncMongo", MongoClient.class, () -> mock(MongoClient.class))
                .withBean("reactiveMongo", com.mongodb.reactivestreams.client.MongoClient.class,
                        () -> mock(com.mongodb.reactivestreams.client.MongoClient.class))
                .withBean(ConnectionFactory.class, () -> connections)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    // 驱动 5 删除了旧 Boot 的 Netty 配置器在 customize 阶段调用的方法。
                    assertThat(context.getBeansOfType(MongoClientSettingsBuilderCustomizer.class).keySet())
                            .contains("nettyDriverCustomizer");
                    MongoClientSettings.Builder settings = MongoClientSettings.builder();
                    context.getBeanProvider(MongoClientSettingsBuilderCustomizer.class)
                            .orderedStream().forEach(customizer -> customizer.customize(settings));
                    assertThat(settings.build().getTransportSettings()).isNotNull();
                    assertThat(context).hasSingleBean(SecurityWebFilterChain.class);
                    WebFilterChainProxy security = context.getBean(WebFilterChainProxy.class);
                    assertAnonymousAccess(security, "/actuator/health", true);
                    assertAnonymousAccess(security, "/orders", false);
                    assertThat(context).hasSingleBean(MongoTemplate.class)
                            .hasSingleBean(ReactiveMongoTemplate.class)
                            .hasSingleBean(MyEventRepository.class)
                            .hasSingleBean(R2dbcEntityTemplate.class);
                    assertThat(context.getBeansOfType(RedisTemplate.class)).isNotEmpty();
                    assertThat(context.getBeansOfType(ReactiveRedisTemplate.class)).isNotEmpty();
                });
    }

    private static void assertAnonymousAccess(WebFilterChainProxy security, String route, boolean permitted) {
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get(route));
        AtomicBoolean reached = new AtomicBoolean();
        security.filter(exchange, request -> Mono.defer(() -> {
            reached.set(true);
            return request.getResponse().setComplete();
        })).block(Duration.ofSeconds(5));
        assertThat(reached.get()).as(route).isEqualTo(permitted);
        if (!permitted) {
            assertThat(exchange.getResponse().getStatusCode()).isIn(HttpStatus.UNAUTHORIZED, HttpStatus.FORBIDDEN);
        }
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
