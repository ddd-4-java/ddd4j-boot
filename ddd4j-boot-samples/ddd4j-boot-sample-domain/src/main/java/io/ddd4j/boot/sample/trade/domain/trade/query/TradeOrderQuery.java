package io.ddd4j.boot.sample.trade.domain.trade.query;

import io.ddd4j.core.cqrs.query.Query;
import io.ddd4j.boot.sample.trade.domain.trade.model.TradeOrder;
import lombok.EqualsAndHashCode;
import lombok.Value;

/**
 * 按租户和订单号查询交易快照。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
@EqualsAndHashCode(callSuper = false)
public class TradeOrderQuery extends Query<TradeOrder> {
    /**
     * 租户编号。
     */
    String tenantId;
    /**
     * 租户内订单编号。
     */
    String orderNo;

    /**
     * 按租户和订单号限定查询范围。
     *
     * @param tenantId 租户标识
     * @param orderNo 业务订单号
     */
    public TradeOrderQuery(final String tenantId, final String orderNo) {
        this.tenantId = tenantId;
        this.orderNo = orderNo;
    }
}
