package io.ddd4j.boot.sample.trade.client.query;

import lombok.Data;

/**
 * 按商品名或订单状态分页，页号从 1 开始。租户由请求上下文提供。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
@Data
public class CatalogPageQuery {
    private int page = 1;
    private int size = 20;
    private String name;
    private String state;

    /** 创建默认查询，初始页码为 1，每页 20 条。 */
    public CatalogPageQuery() {
    }

    /**
     * 对一次请求加载的父记录数和偏移量设置上限。
     */
    public void validate() {
        if (page < 1 || size < 1 || size > 100 || (page - 1L) * size > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("页号或每页数量超出范围");
        }
    }
}
