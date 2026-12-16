package io.ddd4j.boot.sample.order.domain.event;


/**
 * 订单发货事件
 */

public class OrderShippedEvent extends DomainEvent {

    private final Long orderId;
    private final String orderNo;
    private final Long userId;
    private final String trackingNumber;
    private final String logisticsCompany;

    /**
     * 创建发货事件。
     * @param orderId 订单标识
     * @param orderNo 订单号
     * @param userId 用户标识
     * @param trackingNumber 物流单号
     * @param logisticsCompany 物流公司
     */
    public OrderShippedEvent(Long orderId, String orderNo, Long userId, String trackingNumber, String logisticsCompany) {
        this.orderId = orderId;
        this.orderNo = orderNo;
        this.userId = userId;
        this.trackingNumber = trackingNumber;
        this.logisticsCompany = logisticsCompany;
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

    /** {@return 物流单号} */
    public String getTrackingNumber() {
        return trackingNumber;
    }

    /** {@return 物流公司} */
    public String getLogisticsCompany() {
        return logisticsCompany;
    }
}

