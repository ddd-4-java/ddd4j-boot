package io.ddd4j.boot.mq.core.config;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.ddd4j.mq.delivery.MQDeliveryObserver;
import io.ddd4j.mq.delivery.MQDeliveryPolicy;
import io.ddd4j.mq.delivery.MQInboxStore;
import io.ddd4j.mq.delivery.MQOutboxSender;
import io.ddd4j.mq.delivery.NoopMQDeliveryObserver;
import io.ddd4j.mq.integration.ReliableEventWriter;
import io.ddd4j.spring.delivery.SpringIntegrationEventWriter;
import io.ddd4j.spring.delivery.SpringMQInboxStore;
import io.ddd4j.spring.delivery.SpringOutboxDispatcher;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Spring/JPA 可靠投递自动配置，默认关闭，不创建内存存储或伪造 Broker。
 */
@AutoConfiguration(after = Ddd4jMQAutoConfiguration.class, afterName = {
        "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        "org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration"})
@ConditionalOnClass(value = {ReliableEventWriter.class, SpringIntegrationEventWriter.class,
        SpringMQInboxStore.class, SpringOutboxDispatcher.class},
        name = {"io.ddd4j.data.mq.store.jpa.JpaMQOutboxStore", "jakarta.persistence.EntityManagerFactory",
                "org.springframework.orm.jpa.SharedEntityManagerCreator", "tools.jackson.databind.ObjectMapper"})
@ConditionalOnProperty(prefix = "ddd4j.mq", name = {"enabled", "reliable.enabled"}, havingValue = "true")
public class Ddd4jReliableDeliveryAutoConfiguration {

    /**
     * 创建可靠投递配置，供 Spring 在启用可靠投递时装配 JPA 收发组件。
     */
    public Ddd4jReliableDeliveryAutoConfiguration() {
    }

    /**
     * 创建参与业务 Spring 事务的可靠事件写入器。
     *
     * @param entityManagerFactory 业务 JPA 工厂
     * @param transactionManager   业务 Spring 事务管理器
     * @param objectMapper         可选公开协议序列化器
     * @return 可靠事件写入器
     */
    @Bean
    @ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(ReliableEventWriter.class)
    @ConditionalOnBean({EntityManagerFactory.class, PlatformTransactionManager.class})
    public ReliableEventWriter springIntegrationEventWriter(EntityManagerFactory entityManagerFactory,
                                                            PlatformTransactionManager transactionManager,
                                                            ObjectProvider<ObjectMapper> objectMapper) {
        ObjectMapper mapper = objectMapper.getIfAvailable(
                () -> JsonMapper.builder().findAndAddModules().build());
        return new SpringIntegrationEventWriter(entityManagerFactory, transactionManager, mapper);
    }

    /**
     * 创建参与现有消费事务的 Inbox 存储。
     *
     * @param entityManagerFactory 消费业务 JPA 工厂
     * @return 消费事务内 Inbox 存储
     */
    @Bean
    @ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(MQInboxStore.class)
    @ConditionalOnBean({EntityManagerFactory.class, PlatformTransactionManager.class})
    public MQInboxStore springMQInboxStore(EntityManagerFactory entityManagerFactory) {
        return new SpringMQInboxStore(entityManagerFactory);
    }

    /**
     * 创建独立短事务 Outbox 派发器，支持应用覆盖策略和观察器。
     *
     * @param entityManagerFactory 独立 JPA 资源工厂
     * @param sender               等待 Broker ACK 的发送端口
     * @param policy               可选租约与重试策略
     * @param observer             可选投递观察器
     * @return Outbox 派发器
     */
    @Bean
    @ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(SpringOutboxDispatcher.class)
    @ConditionalOnBean({EntityManagerFactory.class, MQOutboxSender.class})
    public SpringOutboxDispatcher springOutboxDispatcher(EntityManagerFactory entityManagerFactory,
                                                         MQOutboxSender sender,
                                                         ObjectProvider<MQDeliveryPolicy> policy,
                                                         ObjectProvider<MQDeliveryObserver> observer) {
        return new SpringOutboxDispatcher(entityManagerFactory, sender,
                policy.getIfAvailable(MQDeliveryPolicy::productionDefault),
                observer.getIfAvailable(() -> NoopMQDeliveryObserver.INSTANCE));
    }
}
