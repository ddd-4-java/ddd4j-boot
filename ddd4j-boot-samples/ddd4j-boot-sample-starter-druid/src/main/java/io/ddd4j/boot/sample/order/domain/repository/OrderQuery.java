package io.ddd4j.boot.sample.order.domain.repository;

import io.ddd4j.boot.sample.order.domain.model.vo.OrderStatus;

import java.time.LocalDateTime;

/**
 * 订单查询条件（领域层）
 *
 * <p>用于仓储层的查询条件对象，封装领域层的查询参数。
 * 与应用层的查询对象（application.query.OrderQuery）分离，
 * 保持领域层的独立性。</p>
 *
 * @author DDD4J
 * @since 1.0.0
 */
public class OrderQuery {

    private Long userId;
    private OrderStatus status;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private java.math.BigDecimal minAmount;
    private java.math.BigDecimal maxAmount;
    private Integer pageNum = 1;
    private Integer pageSize = 10;

    /** {@return 用户标识} */
    public Long getUserId() {
        return userId;
    }

    /**
     * {@return 设置用户标识。}
     * @param userId 用户标识
     */
    public OrderQuery setUserId(Long userId) {
        this.userId = userId;
        return this;
    }

    /** {@return 状态} */
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * {@return 设置状态。}
     * @param status 状态
     */
    public OrderQuery setStatus(OrderStatus status) {
        this.status = status;
        return this;
    }

    /** {@return 起始时间} */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * {@return 设置起始时间。}
     * @param startTime 起始时间
     */
    public OrderQuery setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    /** {@return 结束时间} */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /**
     * {@return 设置结束时间。}
     * @param endTime 结束时间
     */
    public OrderQuery setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
        return this;
    }

    /** {@return 金额下限} */
    public java.math.BigDecimal getMinAmount() {
        return minAmount;
    }

    /**
     * {@return 设置金额下限。}
     * @param minAmount 金额下限
     */
    public OrderQuery setMinAmount(java.math.BigDecimal minAmount) {
        this.minAmount = minAmount;
        return this;
    }

    /** {@return 金额上限} */
    public java.math.BigDecimal getMaxAmount() {
        return maxAmount;
    }

    /**
     * {@return 设置金额上限。}
     * @param maxAmount 金额上限
     */
    public OrderQuery setMaxAmount(java.math.BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
        return this;
    }

    /** {@return 当前页码} */
    public Integer getPageNum() {
        return pageNum;
    }

    /**
     * {@return 设置当前页码。}
     * @param pageNum 当前页码
     */
    public OrderQuery setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
        return this;
    }

    /** {@return 每页记录数} */
    public Integer getPageSize() {
        return pageSize;
    }

    /**
     * {@return 设置每页记录数。}
     * @param pageSize 每页记录数
     */
    public OrderQuery setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
        return this;
    }
}

