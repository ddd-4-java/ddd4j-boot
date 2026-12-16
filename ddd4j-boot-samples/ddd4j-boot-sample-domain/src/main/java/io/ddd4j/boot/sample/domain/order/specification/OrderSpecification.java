package io.ddd4j.boot.sample.domain.order.specification;

import io.ddd4j.boot.sample.domain.order.model.aggregate.Order;
import io.ddd4j.boot.sample.domain.order.model.vo.OrderStatus;

import java.time.LocalDateTime;

/**
 * 订单规格（Specification Pattern）
 * 用于封装复杂的业务规则查询条件
 */
public class OrderSpecification {

    /**
     * 订单是否可以取消
     *
     * @param order 订单聚合
     * @return 当前订单能否取消
     */
    public static boolean canCancel(Order order) {
        if (order == null) {
            return false;
        }
        OrderStatus status = order.getStatus();
        return status == OrderStatus.PENDING || status == OrderStatus.PAID;
    }

    /**
     * 订单是否可以支付
     *
     * @param order 订单聚合
     * @return 当前订单能否支付
     */
    public static boolean canPay(Order order) {
        return order != null && order.getStatus() == OrderStatus.PENDING;
    }

    /**
     * 订单是否可以发货
     *
     * @param order 订单聚合
     * @return 当前订单能否发货
     */
    public static boolean canShip(Order order) {
        return order != null && order.getStatus() == OrderStatus.PAID;
    }

    /**
     * 订单是否可以确认收货
     *
     * @param order 订单聚合
     * @return 当前订单能否确认收货
     */
    public static boolean canConfirmDelivery(Order order) {
        return order != null && order.getStatus() == OrderStatus.SHIPPED;
    }

    /**
     * 订单是否可以完成
     *
     * @param order 订单聚合
     * @return 当前订单能否完成
     */
    public static boolean canComplete(Order order) {
        return order != null && order.getStatus() == OrderStatus.DELIVERED;
    }

    /**
     * 订单是否在指定时间范围内创建
     *
     * @param order 订单聚合
     * @param start 时间范围下界
     * @param end 时间范围上界
     * @return 订单创建时间是否位于指定区间内
     */
    public static boolean isCreatedBetween(Order order, LocalDateTime start, LocalDateTime end) {
        if (order == null || order.getCreateTime() == null) {
            return false;
        }
        LocalDateTime createTime = order.getCreateTime();
        return (start == null || !createTime.isBefore(start))
                && (end == null || !createTime.isAfter(end));
    }

    /**
     * 订单金额是否大于指定金额
     *
     * @param order 订单聚合
     * @param amount 金额
     * @return 订单金额是否超过给定金额
     */
    public static boolean isAmountGreaterThan(Order order, java.math.BigDecimal amount) {
        return order != null
                && order.getTotalAmount() != null
                && order.getTotalAmount().amount().compareTo(amount) > 0;
    }
}

