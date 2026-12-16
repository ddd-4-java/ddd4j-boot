package io.ddd4j.boot.sample.trade.domain.goods.model;

import io.ddd4j.core.ddd.model.ValueObject;
import lombok.Value;

/**
 * 门店可购买的目录规格及成交依据。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Value
public class GoodsSkuOffer implements ValueObject {
    /**
     * 目录规格主键。
     */
    private Long skuId;
    /**
     * 下单时的商品名称。
     */
    private String spuName;
    /**
     * 下单时的规格名称。
     */
    private String skuName;
    /**
     * 成交单价，单位为分。
     */
    private Long salePriceCent;

    /**
     * 记录门店可售规格的名称与报价。
     *
     * @param skuId 商品规格标识
     * @param spuName 商品名称
     * @param skuName 规格名称
     * @param salePriceCent 规格售价，以分为单位
     */
    public GoodsSkuOffer(final Long skuId, final String spuName, final String skuName,
            final Long salePriceCent) {
        this.skuId = skuId;
        this.spuName = spuName;
        this.skuName = skuName;
        this.salePriceCent = salePriceCent;
    }
}
