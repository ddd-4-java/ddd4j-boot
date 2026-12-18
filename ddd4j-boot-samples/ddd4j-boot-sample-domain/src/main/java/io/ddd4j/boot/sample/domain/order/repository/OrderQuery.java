package io.ddd4j.boot.sample.domain.order.repository;

import io.ddd4j.boot.sample.domain.order.model.vo.OrderStatus;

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

    /** @return 下单用户标识 */
    public Long getUserId() {
        return userId;
    }

    /**
     * 设置下单用户标识。
     *
     * @param userId 下单用户标识
     * @return 下单用户标识
     */
    public OrderQuery setUserId(Long userId) {
        this.userId = userId;
        return this;
    }

    /** @return 订单状态 */
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * 设置订单状态。
     *
     * @param status 订单状态
     * @return 订单状态
     */
    public OrderQuery setStatus(OrderStatus status) {
        this.status = status;
        return this;
    }

    /** @return 创建时间下界 */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * 设置创建时间下界。
     *
     * @param startTime 创建时间下界
     * @return 创建时间下界
     */
    public OrderQuery setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
        return this;
    }

    /** @return 创建时间上界 */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /**
     * 设置创建时间上界。
     *
     * @param endTime 创建时间上界
     * @return 创建时间上界
     */
    public OrderQuery setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
        return this;
    }

    /** @return 订单金额下限 */
    public java.math.BigDecimal getMinAmount() {
        return minAmount;
    }

    /**
     * 设置订单金额下限。
     *
     * @param minAmount 订单金额下限
     * @return 订单金额下限
     */
    public OrderQuery setMinAmount(java.math.BigDecimal minAmount) {
        this.minAmount = minAmount;
        return this;
    }

    /** @return 订单金额上限 */
    public java.math.BigDecimal getMaxAmount() {
        return maxAmount;
    }

    /**
     * 设置订单金额上限。
     *
     * @param maxAmount 订单金额上限
     * @return 订单金额上限
     */
    public OrderQuery setMaxAmount(java.math.BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
        return this;
    }

    /** @return 页码 */
    public Integer getPageNum() {
        return pageNum;
    }

    /**
     * 设置页码。
     *
     * @param pageNum 页码
     * @return 页码
     */
    public OrderQuery setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
        return this;
    }

    /** @return 每页记录数 */
    public Integer getPageSize() {
        return pageSize;
    }

    /**
     * 设置每页记录数。
     *
     * @param pageSize 每页记录数
     * @return 每页记录数
     */
    public OrderQuery setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
        return this;
    }
}

