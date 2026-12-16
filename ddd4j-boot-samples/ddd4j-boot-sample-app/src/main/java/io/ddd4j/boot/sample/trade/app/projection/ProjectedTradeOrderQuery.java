package io.ddd4j.boot.sample.trade.app.projection;

import lombok.Value;

/**
 * 查询已经构建的交易视图。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class ProjectedTradeOrderQuery {
    /**
     * 业务所属租户标识。
     */
    String tenantId;
    /**
     * 租户内唯一的业务订单号。
     */
    String orderNo;

    /**
     * 按租户与订单号定位查询快照。
     *
     * @param tenantId 业务租户标识
     * @param orderNo 租户内唯一的订单号
     */
    public ProjectedTradeOrderQuery(final String tenantId, final String orderNo) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
    }
}
