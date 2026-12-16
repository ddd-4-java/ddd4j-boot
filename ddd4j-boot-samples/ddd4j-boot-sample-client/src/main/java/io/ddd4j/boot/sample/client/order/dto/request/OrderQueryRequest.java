package io.ddd4j.boot.sample.client.order.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * <p>按用户、订单状态、创建时间或金额筛选订单。默认按创建时间降序查询前 10 条记录。</p>
 */
@Schema(description = "订单查询请求")
public class OrderQueryRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 要查询其订单的用户 ID。 */
    @Schema(description = "用户ID", example = "1001")
    private Long userId;

    /** 用于过滤订单的状态代码，例如 {@code PAID}。 */
    @Schema(description = "订单状态", example = "PENDING",
            allowableValues = {"PENDING", "PAID", "SHIPPED", "DELIVERED", "COMPLETED", "CANCELLED"})
    private String status;

    /** 查询时间段的起点，不能晚于结束时间。 */
    @Schema(description = "开始时间（订单创建时间）", example = "2024-01-01T00:00:00")
    private LocalDateTime startTime;

    /** 查询时间段的终点，不能早于开始时间。 */
    @Schema(description = "结束时间（订单创建时间）", example = "2024-12-31T23:59:59")
    private LocalDateTime endTime;

    /** 要匹配的最小订单总金额，不能高于金额上限。 */
    @Schema(description = "最小金额", example = "100.00")
    private BigDecimal minAmount;

    /** 要匹配的最大订单总金额，不能低于金额下限。 */
    @Schema(description = "最大金额", example = "10000.00")
    private BigDecimal maxAmount;

    /** 用于模糊匹配的订单号文本。 */
    @Schema(description = "订单号（支持模糊查询）", example = "ORD2024")
    private String orderNo;

    /** 从 1 开始的页码，默认请求第一页。 */
    @Schema(description = "页码（从1开始）", example = "1", defaultValue = "1")
    private Integer pageNum = 1;

    /** 每页最多返回的订单数，取值为 1 到 100，默认 10。 */
    @Schema(description = "每页大小", example = "10", defaultValue = "10", maximum = "100")
    private Integer pageSize = 10;

    /** 按创建时间 {@code createTime} 或订单金额 {@code totalAmount} 排序，默认按创建时间。 */
    @Schema(description = "排序字段", example = "createTime",
            allowableValues = {"createTime", "totalAmount"})
    private String sortField = "createTime";

    /** 升序 {@code ASC} 或降序 {@code DESC}，默认降序。 */
    @Schema(description = "排序方向", example = "DESC",
            allowableValues = {"ASC", "DESC"}, defaultValue = "DESC")
    private String sortDirection = "DESC";

    /**
     * <p>读取用户筛选条件。</p>
     *
     * @return {@code Long} 要查询其订单的用户 ID
     */
    public Long getUserId() {
        return userId;
    }

    /**
     * <p>设置用户筛选条件。</p>
     *
     * @param userId {@code Long} 要查询其订单的用户 ID
     */
    public void setUserId(Long userId) {
        this.userId = userId;
    }

    /**
     * <p>读取订单状态筛选条件。</p>
     *
     * @return {@code String} 用于过滤订单的状态代码，例如 {@code PAID}
     */
    public String getStatus() {
        return status;
    }

    /**
     * <p>设置订单状态筛选条件。</p>
     *
     * @param status {@code String} 用于过滤订单的状态代码，例如 {@code PAID}
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * <p>读取创建时间下限。</p>
     *
     * @return {@code LocalDateTime} 查询时间段的起点，不能晚于结束时间
     */
    public LocalDateTime getStartTime() {
        return startTime;
    }

    /**
     * <p>设置创建时间下限。</p>
     *
     * @param startTime {@code LocalDateTime} 查询时间段的起点，不能晚于结束时间
     */
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    /**
     * <p>读取创建时间上限。</p>
     *
     * @return {@code LocalDateTime} 查询时间段的终点，不能早于开始时间
     */
    public LocalDateTime getEndTime() {
        return endTime;
    }

    /**
     * <p>设置创建时间上限。</p>
     *
     * @param endTime {@code LocalDateTime} 查询时间段的终点，不能早于开始时间
     */
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    /**
     * <p>读取订单金额下限。</p>
     *
     * @return {@code BigDecimal} 要匹配的最小订单总金额，不能高于金额上限
     */
    public BigDecimal getMinAmount() {
        return minAmount;
    }

    /**
     * <p>设置订单金额下限。</p>
     *
     * @param minAmount {@code BigDecimal} 要匹配的最小订单总金额，不能高于金额上限
     */
    public void setMinAmount(BigDecimal minAmount) {
        this.minAmount = minAmount;
    }

    /**
     * <p>读取订单金额上限。</p>
     *
     * @return {@code BigDecimal} 要匹配的最大订单总金额，不能低于金额下限
     */
    public BigDecimal getMaxAmount() {
        return maxAmount;
    }

    /**
     * <p>设置订单金额上限。</p>
     *
     * @param maxAmount {@code BigDecimal} 要匹配的最大订单总金额，不能低于金额下限
     */
    public void setMaxAmount(BigDecimal maxAmount) {
        this.maxAmount = maxAmount;
    }

    /**
     * <p>读取订单号查询条件。</p>
     *
     * @return {@code String} 用于模糊匹配的订单号文本
     */
    public String getOrderNo() {
        return orderNo;
    }

    /**
     * <p>设置订单号查询条件。</p>
     *
     * @param orderNo {@code String} 用于模糊匹配的订单号文本
     */
    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    /**
     * <p>读取请求页码。</p>
     *
     * @return {@code Integer} 从 1 开始的页码，默认请求第一页
     */
    public Integer getPageNum() {
        return pageNum;
    }

    /**
     * <p>设置请求页码。</p>
     *
     * @param pageNum {@code Integer} 从 1 开始的页码，默认请求第一页
     */
    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    /**
     * <p>读取每页订单数。</p>
     *
     * @return {@code Integer} 每页最多返回的订单数，取值为 1 到 100，默认 10
     */
    public Integer getPageSize() {
        return pageSize;
    }

    /**
     * <p>设置每页订单数。</p>
     *
     * @param pageSize {@code Integer} 每页最多返回的订单数，取值为 1 到 100，默认 10
     */
    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    /**
     * <p>读取排序字段。</p>
     *
     * @return {@code String} 按创建时间 {@code createTime} 或订单金额 {@code totalAmount} 排序，默认按创建时间
     */
    public String getSortField() {
        return sortField;
    }

    /**
     * <p>设置排序字段。</p>
     *
     * @param sortField {@code String} 按创建时间 {@code createTime} 或订单金额 {@code totalAmount} 排序，默认按创建时间
     */
    public void setSortField(String sortField) {
        this.sortField = sortField;
    }

    /**
     * <p>读取排序方向。</p>
     *
     * @return {@code String} 升序 {@code ASC} 或降序 {@code DESC}，默认降序
     */
    public String getSortDirection() {
        return sortDirection;
    }

    /**
     * <p>设置排序方向。</p>
     *
     * @param sortDirection {@code String} 升序 {@code ASC} 或降序 {@code DESC}，默认降序
     */
    public void setSortDirection(String sortDirection) {
        this.sortDirection = sortDirection;
    }

    /**
     * <p>检查已指定的页码、每页容量、金额区间和创建时间区间。</p>
     *
     * @return {@code boolean} 页码和容量在允许范围内且两个区间均未倒置时为 {@code true}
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
}
