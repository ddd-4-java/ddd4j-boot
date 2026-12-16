package io.ddd4j.boot.sample.order;

import lombok.extern.slf4j.Slf4j;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.cache.CacheConfig;
import io.ddd4j.cache.CacheKit;
import io.ddd4j.cache.local.CaffeineCache;
import io.ddd4j.sample.order.application.IdempotencyPort;
import io.ddd4j.sample.order.application.IntegrationEventPublisher;
import io.ddd4j.sample.order.application.OrderApplicationService;
import io.ddd4j.sample.order.application.OrderReadModelPort;
import io.ddd4j.sample.order.application.OrderTransactionPort;
import io.ddd4j.sample.order.application.OutboxPort;
import io.ddd4j.sample.order.application.OutboxPublisher;
import io.ddd4j.sample.order.application.ResilientIdempotencyPort;
import io.ddd4j.sample.order.application.UnavailableIntegrationEventPublisher;
import io.ddd4j.sample.order.domain.OrderRepository;
import io.ddd4j.sample.order.jdbc.JdbcOrderReadModelPort;
import io.ddd4j.sample.order.jdbc.JdbcOrderRepository;
import io.ddd4j.sample.order.jdbc.JdbcOrderTransactionPort;
import io.ddd4j.sample.order.jdbc.JdbcOutboxPort;
import io.ddd4j.sample.order.jdbc.TransactionalOutboxPublisher;
import io.ddd4j.sample.order.kafka.KafkaIntegrationEventPublisher;
import io.ddd4j.sample.order.redis.RedisIdempotencyPort;
import io.ddd4j.web.core.idempotency.CacheIdempotencyGuard;
import io.ddd4j.web.core.idempotency.IdempotencyGuard;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import redis.clients.jedis.JedisPooled;
import redis.clients.jedis.UnifiedJedis;

import javax.sql.DataSource;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Order 生产基础设施示例：PostgreSQL 事务写侧、Redis 幂等和 Kafka Outbox 发布。
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@EnableConfigurationProperties(OrderSampleProperties.class)
@ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "infrastructure", havingValue = "postgres")
@Slf4j
public class OrderPostgresInfrastructureConfiguration {


    /**
     * 为订单写入和消息保存提供同一事务。
     *
     * @param dataSource 订单数据库连接池
     * @return 订单事务端口
     */
    @Bean
    public JdbcOrderTransactionPort orderTransactionPort(DataSource dataSource) {
        return new JdbcOrderTransactionPort(dataSource);
    }

    /**
     * 使用 JDBC 持久化订单聚合。
     *
     * @param transaction 订单与消息共用的 JDBC 事务端口
     * @return 订单仓储
     */
    @Bean
    public OrderRepository orderRepository(JdbcOrderTransactionPort transaction) {
        return new JdbcOrderRepository(transaction);
    }

    /**
     * 将订单事件与业务数据写入同一数据库。
     *
     * @param transaction 订单与消息共用的 JDBC 事务端口
     * @param objectMapper 事件载荷序列化器
     * @return 待发布消息端口
     */
    @Bean
    public OutboxPort orderOutboxPort(JdbcOrderTransactionPort transaction, ObjectMapper objectMapper) {
        return new JdbcOutboxPort(transaction, objectMapper);
    }

    /**
     * 使用独立的查询模型读取订单。
     *
     * @param transaction 订单与消息共用的 JDBC 事务端口
     * @return 订单查询模型端口
     */
    @Bean
    public OrderReadModelPort orderReadModelPort(JdbcOrderTransactionPort transaction) {
        return new JdbcOrderReadModelPort(transaction);
    }

    /**
     * 创建订单幂等存储使用的 Redis 客户端。
     *
     * @param properties 订单示例配置
     * @return 可关闭的 Redis 客户端
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(UnifiedJedis.class)
    @ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "redis-enabled", havingValue = "true",
            matchIfMissing = true)
    public UnifiedJedis orderRedisClient(OrderSampleProperties properties) {
        return new JedisPooled(properties.getRedisHost(), properties.getRedisPort());
    }

    /**
     * 装配支付幂等端口，未启用 Redis 时使用单实例缓存。
     *
     * @param redisClientProvider 可选的 Redis 客户端
     * @return 支付幂等端口
     */
    @Bean
    @ConditionalOnMissingBean(IdempotencyPort.class)
    public IdempotencyPort orderIdempotencyPort(ObjectProvider<UnifiedJedis> redisClientProvider) {
        IdempotencyPort fallback = new CacheKitOrderIdempotencyPort();
        UnifiedJedis redisClient = redisClientProvider.getIfAvailable();
        if (Objects.isNull(redisClient)) {
            log.warn("Redis idempotency is disabled; using local CacheKit fallback for this sample instance");
            return fallback;
        }
        return new ResilientIdempotencyPort(new RedisIdempotencyPort(redisClient), fallback);
    }

    /**
     * 创建订单事件使用的 Kafka 生产者。
     *
     * @param properties 订单示例配置
     * @return 字符串键值的 Kafka 生产者
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(Producer.class)
    @ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "kafka-enabled", havingValue = "true",
            matchIfMissing = true)
    public Producer<String, String> orderKafkaProducer(OrderSampleProperties properties) {
        Map<String, Object> producerProperties = new HashMap<>();
        producerProperties.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, properties.getKafkaBootstrapServers());
        producerProperties.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        producerProperties.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        producerProperties.put(ProducerConfig.ACKS_CONFIG, "all");
        producerProperties.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        return new KafkaProducer<>(producerProperties);
    }

    /**
     * 将订单集成事件序列化后发布到配置的主题。
     *
     * @param orderKafkaProducer 订单事件的 Kafka 生产者
     * @param objectMapper 事件载荷序列化器
     * @param properties 订单示例配置
     * @return 订单集成事件发布器
     */
    @Bean
    @ConditionalOnMissingBean(IntegrationEventPublisher.class)
    @ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "kafka-enabled", havingValue = "true",
            matchIfMissing = true)
    public IntegrationEventPublisher orderIntegrationEventPublisher(Producer<String, String> orderKafkaProducer,
                                                                    ObjectMapper objectMapper,
                                                                    OrderSampleProperties properties) {
        return new KafkaIntegrationEventPublisher(orderKafkaProducer, objectMapper, properties.getKafkaTopic());
    }

    /**
     * 组装订单消息发布器，未启用 Kafka 时保留待发布消息。
     *
     * @param orderOutboxPort 订单待发布消息存储
     * @param publisherProvider 可选的集成事件发布端口
     * @return 订单消息发布器
     */
    @Bean
    public OutboxPublisher orderOutboxPublisher(OutboxPort orderOutboxPort,
                                                ObjectProvider<IntegrationEventPublisher> publisherProvider) {
        IntegrationEventPublisher publisher = publisherProvider.getIfAvailable();
        if (Objects.isNull(publisher)) {
            log.warn("Kafka publisher is disabled; Order Outbox messages will remain pending for retry");
            publisher = new UnavailableIntegrationEventPublisher(
                    "Order Kafka publisher is disabled; Outbox message remains pending");
        }
        return new OutboxPublisher(orderOutboxPort, publisher);
    }

    /**
     * 将投递结果写回纳入数据库事务。
     *
     * @param transaction 订单与消息共用的 JDBC 事务端口
     * @param orderOutboxPublisher 订单消息发布器
     * @return 事务消息发布器
     */
    @Bean
    public TransactionalOutboxPublisher transactionalOutboxPublisher(JdbcOrderTransactionPort transaction,
                                                                     OutboxPublisher orderOutboxPublisher) {
        return new TransactionalOutboxPublisher(transaction, orderOutboxPublisher);
    }

    /**
     * 按批次和间隔调度订单消息投递。
     *
     * @param transactionalOutboxPublisher 在事务内更新投递状态的发布器
     * @param properties 订单示例配置
     * @return 订单消息调度器
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "outbox-scheduler-enabled", havingValue = "true",
            matchIfMissing = true)
    public OrderOutboxScheduler orderOutboxScheduler(TransactionalOutboxPublisher transactionalOutboxPublisher,
                                                     OrderSampleProperties properties) {
        return new OrderOutboxScheduler(transactionalOutboxPublisher, properties);
    }

    /**
     * 使用数据库事务装配订单服务。
     *
     * @param orderRepository 订单仓储
     * @param orderOutboxPort 订单待发布消息存储
     * @param orderReadModelPort 订单查询模型端口
     * @param orderIdempotencyPort 支付幂等端口
     * @param orderTransactionPort 订单写入事务端口
     * @return 持久化订单服务
     */
    @Bean
    public OrderApplicationService orderApplicationService(OrderRepository orderRepository,
                                                           OutboxPort orderOutboxPort,
                                                           OrderReadModelPort orderReadModelPort,
                                                           IdempotencyPort orderIdempotencyPort,
                                                           OrderTransactionPort orderTransactionPort) {
        return new OrderApplicationService(orderRepository, orderOutboxPort, orderReadModelPort,
                orderIdempotencyPort, orderTransactionPort);
    }

    /**
     * 将 Web 层已验证的 CacheKit 原子幂等状态机适配为订单应用端口，仅用于 Redis 不可用时的单实例降级。
     */
    private static final class CacheKitOrderIdempotencyPort implements IdempotencyPort {

        private static final String CACHE_NAME = "ddd4j-sample-order-idempotency";
        private final IdempotencyGuard guard;

        CacheKitOrderIdempotencyPort() {
            // CacheIdempotencyGuard 要求 CAS 缓存已显式注册到 CacheKit，此处按需注册本地 Caffeine 实现
            if (Objects.isNull(CacheKit.getCache(CACHE_NAME))) {
                CacheKit.register(CACHE_NAME, CaffeineCache.create(CacheConfig.builder(CACHE_NAME).build()));
            }
            this.guard = new CacheIdempotencyGuard(CACHE_NAME);
        }

        @Override
        public boolean acquire(String key, Duration ttl) {
            return guard.acquire(key, ttl);
        }

        @Override
        public void complete(String key, Object result) {
            guard.complete(key);
        }

        @Override
        public void release(String key) {
            guard.release(key);
        }
    }
}
