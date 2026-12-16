package io.ddd4j.boot.sample.order;

import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.subject.memory.InMemorySubject;
import io.ddd4j.core.subject.memory.InMemorySubjectProvider;
import io.ddd4j.sample.order.application.OrderApplicationService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 将本模块的订单应用服务连接到内存适配器。
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OrderSampleProperties.class)
public class OrderSampleConfiguration {

    /** 装配内存订单服务和示例身份提供者。 */
    public OrderSampleConfiguration() {
    }

    /**
     * 为每个应用上下文创建一组内存端口。
     *
     * @return 内存订单适配器
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "infrastructure", havingValue = "in-memory",
            matchIfMissing = true)
    public InMemoryOrderAdapters orderAdapters() {
        return new InMemoryOrderAdapters();
    }

    /**
     * 使用本地适配器装配订单服务。
     *
     * @param adapters 实现订单所需端口的内存适配器
     * @return 内存订单服务
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.sample.order", name = "infrastructure", havingValue = "in-memory",
            matchIfMissing = true)
    public OrderApplicationService orderApplicationService(InMemoryOrderAdapters adapters) {
        return new OrderApplicationService(adapters, adapters, adapters, adapters, adapters);
    }

    /**
     * 本地示例的 Bearer Subject。生产应用应由 Sa-Token、Spring Security 或企业认证实现替换。
     *
     * @return 本地示例的身份提供者
     */
    @Bean
    public SubjectProvider subjectProvider() {
        return new InMemorySubjectProvider(new InMemorySubject(event -> {
            // 示例仅验证 Subject SPI 与 Bearer 桥接，不额外持久化认证事件。
        }));
    }
}
