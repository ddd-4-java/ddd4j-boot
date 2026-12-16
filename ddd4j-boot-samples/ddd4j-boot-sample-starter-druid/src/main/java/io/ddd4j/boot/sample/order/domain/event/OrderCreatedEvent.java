package io.ddd4j.boot.sample.order.domain.event;


/**
 * 订单创建事件
 */

public class OrderCreatedEvent extends DomainEvent {

    private final Long orderId;
    private final String orderNo;
    private final Long userId;
    private final String totalAmount;

    /**
     * 创建订单创建事件。
     * @param orderId 订单标识
     * @param orderNo 订单号
     * @param userId 用户标识
     * @param totalAmount 订单总金额
     */
    public OrderCreatedEvent(Long orderId, String orderNo, Long userId, String totalAmount) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.userId = userId;
        this.totalAmount = totalAmount;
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

    /** {@return 订单总金额} */
    public String getTotalAmount() {
        return totalAmount;
    }
}

