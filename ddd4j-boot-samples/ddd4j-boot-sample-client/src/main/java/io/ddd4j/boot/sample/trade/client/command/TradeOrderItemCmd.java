package io.ddd4j.boot.sample.trade.client.command;

import lombok.Data;

/**
 * 一条购买请求，按请求中的顺序生成稳定行号。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Data
public class TradeOrderItemCmd {
    /**
     * 租户内的规格编码。
     */
    private String skuCode;
    /**
     * 购买件数。
     */
    private Long quantity;

    /** 创建待填写规格编码和购买数量的订单明细。 */
    public TradeOrderItemCmd() {
    }
}
