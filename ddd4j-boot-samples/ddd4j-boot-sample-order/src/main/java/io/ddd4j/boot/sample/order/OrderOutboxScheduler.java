package io.ddd4j.boot.sample.order;

import lombok.extern.slf4j.Slf4j;
import io.ddd4j.sample.order.application.OutboxDispatchResult;
import io.ddd4j.sample.order.jdbc.TransactionalOutboxPublisher;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.Objects;

/**
 * 周期性发送事务 Outbox 中仍待发布的订单集成事件。
 */
@Slf4j
public final class OrderOutboxScheduler {


    private final TransactionalOutboxPublisher publisher;
    private final OrderSampleProperties properties;

    /**
     * 按示例配置的批次大小和间隔调度消息投递。
     *
     * @param publisher 按事务投递订单消息的发布器
     * @param properties 订单示例配置
     */
    public OrderOutboxScheduler(TransactionalOutboxPublisher publisher, OrderSampleProperties properties) {
        this.publisher = Objects.requireNonNull(publisher, "publisher must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
    }

    /** 按批次尝试投递待发布消息，失败的消息留待后续重试。 */
    @Scheduled(fixedDelayString = "${ddd4j.sample.order.outbox-delay-millis:5000}")
    public void publishPending() {
        OutboxDispatchResult result = publisher.publishPending(properties.getOutboxBatchSize());
        if (result.failed() > 0) {
            log.warn("Order Outbox dispatch retained {} failed messages for retry", result.failed());
        }
        if (result.published() > 0) {
            log.info("Order Outbox published {}/{} messages", result.published(), result.attempted());
        }
    }
}
