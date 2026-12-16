package io.ddd4j.boot.sample.order.application.query;

import io.ddd4j.boot.sample.order.domain.model.vo.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;


import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单查询参数
 *
 * <p>用于订单列表查询的查询条件，包含分页参数和业务查询条件。
 * 遵循CQRS模式，将查询参数与命令参数分离。</p>
 *
 * @author DDD4J
 * @since 1.0.0
 */
@Schema(description = "订单查询参数")

public class OrderQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户ID
     * 查询指定用户的订单列表
     */
    @Schema(description = "用户ID", example = "1001")
    private Long userId;

    /**
     * 订单状态
     * 根据订单状态筛选：PENDING-待支付, PAID-已支付, SHIPPED-已发货, DELIVERED-已送达, COMPLETED-已完成, CANCELLED-已取消
     */
    @Schema(description = "订单状态", example = "PENDING", allowableValues = {"PENDING", "PAID", "SHIPPED", "DELIVERED", "COMPLETED", "CANCELLED"})
    private OrderStatus status;

    /**
     * 开始时间
     * 查询创建时间大于等于此时间的订单
     */
    @Schema(description = "开始时间（订单创建时间）", example = "2024-01-01T00:00:00")
    private LocalDateTime startTime;

    /**
     * 结束时间
     * 查询创建时间小于等于此时间的订单
     */
    @Schema(description = "结束时间（订单创建时间）", example = "2024-12-31T23:59:59")
    private LocalDateTime endTime;

    /**
     * 最小金额
     * 查询订单总金额大于等于此金额的订单
     */
    @Schema(description = "最小金额", example = "100.00")
    private java.math.BigDecimal minAmount;

    /**
     * 最大金额
     * 查询订单总金额小于等于此金额的订单
     */
    @Schema(description = "最大金额", example = "10000.00")
    private java.math.BigDecimal maxAmount;

    /**
     * 订单号（模糊查询）
     * 支持订单号模糊匹配
     */
    @Schema(description = "订单号（支持模糊查询）", example = "ORD2024")
    private String orderNo;

    /**
     * 页码
     * 从1开始，默认为1
     */
    @Schema(description = "页码（从1开始）", example = "1", defaultValue = "1")
    private Integer pageNum = 1;

    /**
     * 每页大小
     * 默认每页10条记录，最大不超过100
     */
    @Schema(description = "每页大小", example = "10", defaultValue = "10", maximum = "100")
    private Integer pageSize = 10;

    /**
     * 排序字段
     * 可选值：createTime（创建时间）、totalAmount（订单金额）
     */
    @Schema(description = "排序字段", example = "createTime", allowableValues = {"createTime", "totalAmount"})
    private String sortField = "createTime";

    /**
     * 排序方向
     * ASC-升序，DESC-降序，默认为降序
     */
    @Schema(description = "排序方向", example = "DESC", allowableValues = {"ASC", "DESC"}, defaultValue = "DESC")
    private String sortDirection = "DESC";

    /**
     * 验证查询参数
     *
     * @return 验证结果，true表示参数有效
     */
    public boolean isValid() {
        if (pageNum != null && pageNum < 1) {
            return false;
        }
        if (pageSize != null && (pageSize < 1 || pageSize > 100)) {
            return false;
        }
        if (minAmount != null && maxAmount != null && minAmount.compareTo(maxAmount) > 0) {
            return false;
        }
        if (startTime != null && endTime != null && startTime.isAfter(endTime)) {
            return false;
        }
        return true;
    }

    /** {@return 用户标识} */
    public Long getUserId() {
        return userId;
    }

    /**
     * 设置用户标识。
     * @param userId 用户标识
     */
    public void setUserId(Long userId) {
        this.userId = userId;
    }

    /** {@return 状态} */
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * 设置状态。
     * @param status 状态
     */
    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    /** {@return 起始时间} */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * 设置起始时间。
     * @param startTime 起始时间
     */
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    /** {@return 结束时间} */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /**
     * 设置结束时间。
     * @param endTime 结束时间
     */
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    /** {@return 金额下限} */
    public java.math.BigDecimal getMinAmount() {
        return minAmount;
    }

    /**
     * 设置金额下限。
     * @param minAmount 金额下限
     */
    public void setMinAmount(java.math.BigDecimal minAmount) {
        this.minAmount = minAmount;
    }

    /** {@return 金额上限} */
    public java.math.BigDecimal getMaxAmount() {
        return maxAmount;
    }

    /**
     * 设置金额上限。
     * @param maxAmount 金额上限
     */
    public void setMaxAmount(java.math.BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
    }

    /** {@return 订单号} */
    public String getOrderNo() {
        return orderNo;
    }

    /**
     * 设置订单号。
     * @param orderNo 订单号
     */
    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    /** {@return 当前页码} */
    public Integer getPageNum() {
        return pageNum;
    }

    /**
     * 设置当前页码。
     * @param pageNum 当前页码
     */
    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    /** {@return 每页记录数} */
    public Integer getPageSize() {
        return pageSize;
    }

    /**
     * 设置每页记录数。
     * @param pageSize 每页记录数
     */
    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    /** {@return 排序字段} */
    public String getSortField() {
        return sortField;
    }

    /**
     * 设置排序字段。
     * @param sortField 排序字段
     */
    public void setSortField(String sortField) {
        this.sortField = sortField;
    }

    /** {@return 排序方向} */
    public String getSortDirection() {
        return sortDirection;
    }

    /**
     * 设置排序方向。
     * @param sortDirection 排序方向
     */
    public void setSortDirection(String sortDirection) {
        this.sortDirection = sortDirection;
    }
}

