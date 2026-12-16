package io.ddd4j.boot.sample.domain.order.event;

import java.time.LocalDateTime;

/**
 * 领域事件基类
 */
public abstract class DomainEvent {

    private final LocalDateTime occurredOn;

    /**
     * 创建领域事件。
     */
    protected DomainEvent() {
        this.occurredOn = LocalDateTime.now();
    }

    /** @return 事件发生时间 */
    public LocalDateTime getOccurredOn() {
        return occurredOn;
    }
}

