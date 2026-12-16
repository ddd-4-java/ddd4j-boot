package io.ddd4j.boot.sample.order.domain.event;


/**
 * 订单支付事件
 */

public class OrderPaidEvent extends DomainEvent {

    private final Long orderId;
    private final String orderNo;
    private final Long userId;
    private final String paymentMethod;

    /**
     * 创建订单支付事件。
     * @param orderId 订单标识
     * @param orderNo 订单号
     * @param userId 用户标识
     * @param paymentMethod 支付方式
     */
    public OrderPaidEvent(Long orderId, String orderNo, Long userId, String paymentMethod) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.userId = userId;
        this.paymentMethod = paymentMethod;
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

    /** {@return 支付方式} */
    public String getPaymentMethod() {
        return paymentMethod;
    }
}

