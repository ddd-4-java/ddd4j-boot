package io.ddd4j.boot.sample.order;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 独立订单示例的运行配置。
 *
 * <p>默认使用内存适配器；生产演示通过 {@code infrastructure=postgres} 同时启用 PostgreSQL、Redis、Kafka
 * 和事务 Outbox。
 */
@ConfigurationProperties(prefix = "ddd4j.sample.order")
public class OrderSampleProperties {

    /** 使用内存模式和默认的消息投递参数。 */
    public OrderSampleProperties() {
    }

    private String infrastructure = "in-memory";

    private String kafkaBootstrapServers = "localhost:9092";

    private String kafkaTopic = "ddd4j.sample.order.events";

    private String redisHost = "localhost";

    private int redisPort = 6379;

    private boolean redisEnabled = true;

    private boolean kafkaEnabled = true;

    private boolean outboxSchedulerEnabled = true;

    private int outboxBatchSize = 100;

    private long outboxDelayMillis = 5000L;

    /**
     * 读取订单基础设施模式。
     *
     * @return 订单基础设施模式
     */
    public String getInfrastructure() {
        return infrastructure;
    }

    /**
     * 配置订单基础设施模式。
     *
     * @param infrastructure 订单基础设施模式
     */
    public void setInfrastructure(String infrastructure) {
        this.infrastructure = infrastructure;
    }

    /**
     * 读取Kafka 引导服务器地址。
     *
     * @return Kafka 引导服务器地址
     */
    public String getKafkaBootstrapServers() {
        return kafkaBootstrapServers;
    }

    /**
     * 配置Kafka 引导服务器地址。
     *
     * @param kafkaBootstrapServers Kafka 引导服务器地址
     */
    public void setKafkaBootstrapServers(String kafkaBootstrapServers) {
        this.kafkaBootstrapServers = kafkaBootstrapServers;
    }

    /**
     * 读取接收订单事件的 Kafka 主题。
     *
     * @return 接收订单事件的 Kafka 主题
     */
    public String getKafkaTopic() {
        return kafkaTopic;
    }

    /**
     * 配置接收订单事件的 Kafka 主题。
     *
     * @param kafkaTopic 接收订单事件的 Kafka 主题
     */
    public void setKafkaTopic(String kafkaTopic) {
        this.kafkaTopic = kafkaTopic;
    }

    /**
     * 读取Redis 主机地址。
     *
     * @return Redis 主机地址
     */
    public String getRedisHost() {
        return redisHost;
    }

    /**
     * 配置Redis 主机地址。
     *
     * @param redisHost Redis 主机地址
     */
    public void setRedisHost(String redisHost) {
        this.redisHost = redisHost;
    }

    /**
     * 读取Redis 端口。
     *
     * @return Redis 端口
     */
    public int getRedisPort() {
        return redisPort;
    }

    /**
     * 配置Redis 端口。
     *
     * @param redisPort Redis 端口
     */
    public void setRedisPort(int redisPort) {
        this.redisPort = redisPort;
    }

    /**
     * 读取是否启用 Redis 幂等存储。
     *
     * @return 是否启用 Redis 幂等存储
     */
    public boolean isRedisEnabled() {
        return redisEnabled;
    }

    /**
     * 配置是否启用 Redis 幂等存储。
     *
     * @param redisEnabled 是否启用 Redis 幂等存储
     */
    public void setRedisEnabled(boolean redisEnabled) {
        this.redisEnabled = redisEnabled;
    }

    /**
     * 读取是否启用 Kafka 消息投递。
     *
     * @return 是否启用 Kafka 消息投递
     */
    public boolean isKafkaEnabled() {
        return kafkaEnabled;
    }

    /**
     * 配置是否启用 Kafka 消息投递。
     *
     * @param kafkaEnabled 是否启用 Kafka 消息投递
     */
    public void setKafkaEnabled(boolean kafkaEnabled) {
        this.kafkaEnabled = kafkaEnabled;
    }

    /**
     * 读取是否定时投递待发布消息。
     *
     * @return 是否定时投递待发布消息
     */
    public boolean isOutboxSchedulerEnabled() {
        return outboxSchedulerEnabled;
    }

    /**
     * 配置是否定时投递待发布消息。
     *
     * @param outboxSchedulerEnabled 是否定时投递待发布消息
     */
    public void setOutboxSchedulerEnabled(boolean outboxSchedulerEnabled) {
        this.outboxSchedulerEnabled = outboxSchedulerEnabled;
    }

    /**
     * 读取单次调度最多投递的消息数量。
     *
     * @return 单次调度最多投递的消息数量
     */
    public int getOutboxBatchSize() {
        return outboxBatchSize;
    }

    /**
     * 配置单次调度最多投递的消息数量。
     *
     * @param outboxBatchSize 单次调度最多投递的消息数量
     */
    public void setOutboxBatchSize(int outboxBatchSize) {
        this.outboxBatchSize = outboxBatchSize;
    }

    /**
     * 读取两次投递间的延迟毫秒数。
     *
     * @return 两次投递间的延迟毫秒数
     */
    public long getOutboxDelayMillis() {
        return outboxDelayMillis;
    }

    /**
     * 配置两次投递间的延迟毫秒数。
     *
     * @param outboxDelayMillis 两次投递间的延迟毫秒数
     */
    public void setOutboxDelayMillis(long outboxDelayMillis) {
        this.outboxDelayMillis = outboxDelayMillis;
    }
}
