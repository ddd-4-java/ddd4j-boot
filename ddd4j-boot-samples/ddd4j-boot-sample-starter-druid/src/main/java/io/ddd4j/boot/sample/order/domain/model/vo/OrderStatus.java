package io.ddd4j.boot.sample.order.domain.model.vo;


/**
 * 订单状态值对象
 */

public enum OrderStatus {

    /** 等待付款。 */
    PENDING("PENDING", "待支付"),
    /** 已付款。 */
    PAID("PAID", "已支付"),
    /** 已发货。 */
    SHIPPED("SHIPPED", "已发货"),
    /** 已签收。 */
    DELIVERED("DELIVERED", "已送达"),
    /** 已完成。 */
    COMPLETED("COMPLETED", "已完成"),
    /** 已取消。 */
    CANCELLED("CANCELLED", "已取消");

    /** 订单状态编码。 */
    private final String code;
    /** 订单状态描述。 */
    private final String description;

    OrderStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /** @return 业务编码 */
    public String getCode() {
        return code;
    }

    /** @return 状态说明 */
    public String getDescription() {
        return description;
    }

    /**
     * @param target 目标状态
     * @return 当前状态是否允许切换到目标状态
     */
    public boolean canTransitionTo(OrderStatus target) {
        switch (this) {
            case PENDING:
                return target == PAID || target == CANCELLED;
            case PAID:
                return target == SHIPPED || target == CANCELLED;
            case SHIPPED:
                return target == DELIVERED;
            case DELIVERED:
                return target == COMPLETED;
            case COMPLETED:
            case CANCELLED:
            default:
                return false;
        }
    }
}
