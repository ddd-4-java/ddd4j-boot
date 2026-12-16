package io.ddd4j.boot.sample.client.order.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.List;

/**
 * <p>封装当前页订单和跨页统计。使用 {@link #of} 可根据总记录数和每页容量计算翻页信息。</p>
 */
@Schema(description = "订单分页响应")
public class OrderPageResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 按服务端返回顺序排列的本页订单。 */
    @Schema(description = "订单列表")
    private List<OrderResponse> records;

    /** 所有符合筛选条件的订单数量，包含其他页的订单。 */
    @Schema(description = "总记录数", example = "100")
    private Long total;

    /** 当前结果所在的页码，从 1 开始。 */
    @Schema(description = "当前页码（从1开始）", example = "1")
    private Integer pageNum;

    /** 分页时每页可容纳的最大订单数。 */
    @Schema(description = "每页大小", example = "10")
    private Integer pageSize;

    /** 匹配订单按每页容量分组后的页数。 */
    @Schema(description = "总页数", example = "10")
    private Integer totalPages;

    /** 当前页之前还有结果页时为 {@code true}。 */
    @Schema(description = "是否有上一页", example = "false")
    private Boolean hasPrevious;

    /** 当前页之后还有结果页时为 {@code true}。 */
    @Schema(description = "是否有下一页", example = "true")
    private Boolean hasNext;

    /** <p>创建空的分页响应，供 JSON 反序列化逐项填充。</p> */
    public OrderPageResponse() {
    }

    /**
     * <p>使用调用方提供的记录和翻页信息构造响应，直接保留已计算的页数与导航标记。</p>
     *
     * @param records {@code List<OrderResponse>} 当前页的订单列表
     * @param total {@code Long} 所有匹配订单的数量
     * @param pageNum {@code Integer} 当前页码，从 1 开始
     * @param pageSize {@code Integer} 每页可容纳的订单数，应大于零
     * @param totalPages {@code Integer} 结果总页数
     * @param hasPrevious {@code Boolean} 是否存在上一页
     * @param hasNext {@code Boolean} 是否存在下一页
     */
    public OrderPageResponse(List<OrderResponse> records, Long total, Integer pageNum,
                             Integer pageSize, Integer totalPages,
                             Boolean hasPrevious, Boolean hasNext) {
        this.records = records;
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.totalPages = totalPages;
        this.hasPrevious = hasPrevious;
        this.hasNext = hasNext;
    }

    /**
     * <p>按总记录数和每页容量向上取整计算总页数，并根据当前页码标记上一页和下一页。</p>
     *
     * @param records {@code List<OrderResponse>} 当前页的订单列表
     * @param total {@code Long} 所有匹配订单的数量
     * @param pageNum {@code Integer} 当前页码，从 1 开始
     * @param pageSize {@code Integer} 每页可容纳的订单数，应大于零
     * @return {@code OrderPageResponse} 带有分页统计和翻页标记的订单列表
     */
    public static OrderPageResponse of(List<OrderResponse> records, Long total, Integer pageNum, Integer pageSize) {
        int totalPages = (int) Math.ceil((double) total / pageSize);
        boolean hasPrevious = pageNum > 1;
        boolean hasNext = pageNum < totalPages;

        return new OrderPageResponse(records, total, pageNum, pageSize, totalPages, hasPrevious, hasNext);
    }

    /**
     * <p>读取当前页的订单列表。</p>
     *
     * @return {@code List<OrderResponse>} 按服务端返回顺序排列的本页订单
     */
    public List<OrderResponse> getRecords() {
        return records;
    }

    /**
     * <p>设置当前页的订单列表。</p>
     *
     * @param records {@code List<OrderResponse>} 按服务端返回顺序排列的本页订单
     */
    public void setRecords(List<OrderResponse> records) {
        this.records = records;
    }

    /**
     * <p>读取匹配的订单总数。</p>
     *
     * @return {@code Long} 所有符合筛选条件的订单数量，包含其他页的订单
     */
    public Long getTotal() {
        return total;
    }

    /**
     * <p>设置匹配的订单总数。</p>
     *
     * @param total {@code Long} 所有符合筛选条件的订单数量，包含其他页的订单
     */
    public void setTotal(Long total) {
        this.total = total;
    }

    /**
     * <p>读取当前页码。</p>
     *
     * @return {@code Integer} 当前结果所在的页码，从 1 开始
     */
    public Integer getPageNum() {
        return pageNum;
    }

    /**
     * <p>设置当前页码。</p>
     *
     * @param pageNum {@code Integer} 当前结果所在的页码，从 1 开始
     */
    public void setPageNum(Integer pageNum) {
        this.pageNum = pageNum;
    }

    /**
     * <p>读取每页容量。</p>
     *
     * @return {@code Integer} 分页时每页可容纳的最大订单数
     */
    public Integer getPageSize() {
        return pageSize;
    }

    /**
     * <p>设置每页容量。</p>
     *
     * @param pageSize {@code Integer} 分页时每页可容纳的最大订单数
     */
    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    /**
     * <p>读取总页数。</p>
     *
     * @return {@code Integer} 匹配订单按每页容量分组后的页数
     */
    public Integer getTotalPages() {
        return totalPages;
    }

    /**
     * <p>设置总页数。</p>
     *
     * @param totalPages {@code Integer} 匹配订单按每页容量分组后的页数
     */
    public void setTotalPages(Integer totalPages) {
        this.totalPages = totalPages;
    }

    /**
     * <p>读取上一页标记。</p>
     *
     * @return {@code Boolean} 当前页之前还有结果页时为 {@code true}
     */
    public Boolean getHasPrevious() {
        return hasPrevious;
    }

    /**
     * <p>设置上一页标记。</p>
     *
     * @param hasPrevious {@code Boolean} 当前页之前还有结果页时为 {@code true}
     */
    public void setHasPrevious(Boolean hasPrevious) {
        this.hasPrevious = hasPrevious;
    }

    /**
     * <p>读取下一页标记。</p>
     *
     * @return {@code Boolean} 当前页之后还有结果页时为 {@code true}
     */
    public Boolean getHasNext() {
        return hasNext;
    }

    /**
     * <p>设置下一页标记。</p>
     *
     * @param hasNext {@code Boolean} 当前页之后还有结果页时为 {@code true}
     */
    public void setHasNext(Boolean hasNext) {
        this.hasNext = hasNext;
    }
}
