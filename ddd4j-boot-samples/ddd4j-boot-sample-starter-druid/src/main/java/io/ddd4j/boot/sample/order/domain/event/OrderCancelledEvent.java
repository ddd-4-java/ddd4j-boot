package io.ddd4j.boot.sample.order.domain.event;


/**
 * 订单取消事件
 */

public class OrderCancelledEvent extends DomainEvent {

    private final Long orderId;
    private final String orderNo;
    private final Long userId;
    private final String reason;

    /**
     * 创建订单取消事件。
     * @param orderId 订单标识
     * @param orderNo 订单号
     * @param userId 用户标识
     * @param reason 取消原因
     */
    public OrderCancelledEvent(Long orderId, String orderNo, Long userId, String reason) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.userId = userId;
        this.reason = reason;
    }

    /** {@return 订单标识} */
    public Long getOrderId() {
        return orderId;
    }

    /** {@return 订单号} */
    public String getOrderNo() {
        return orderNo;
    }

    /** {@return 用户标识} */
    public Long getUserId() {
        return userId;
    }

    /** {@return 取消原因} */
    public String getReason() {
        return reason;
    }
}

