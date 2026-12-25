package io.ddd4j.boot.sample.domain.order.model.vo;

/**
 * 订单状态值对象
 */
public enum OrderStatus {

    /** 待支付。 */
    PENDING("PENDING", "待支付"),
    /** 已支付。 */
    PAID("PAID", "已支付"),
    /** 已发货。 */
    SHIPPED("SHIPPED", "已发货"),
    /** 已送达。 */
    DELIVERED("DELIVERED", "已送达"),
    /** 已完成。 */
    COMPLETED("COMPLETED", "已完成"),
    /** 已取消。 */
    CANCELLED("CANCELLED", "已取消");

    private final String code;
    private final String description;

    OrderStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }

    /** @return 状态码 */
    public String getCode() {
        return code;
    }

    /** @return 订单状态说明 */
    public String getDescription() {
        return description;
    }

    /**
     * 检查当前状态是否允许指定的迁移。
     *
     * @param target 拟转入的订单状态
     * @return 是否允许从当前状态迁移至目标状态
     */
    public boolean canTransitionTo(OrderStatus target) {
        return switch (this) {
            case PENDING -> target == PAID || target == CANCELLED;
            case PAID -> target == SHIPPED || target == CANCELLED;
            case SHIPPED -> target == DELIVERED;
            case DELIVERED -> target == COMPLETED;
            case COMPLETED, CANCELLED -> false;
        };
    }
}
