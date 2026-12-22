package io.ddd4j.boot.sample.catalog;

import io.ddd4j.annotation.invocation.CatchAndLog;
import io.ddd4j.boot.sample.trade.app.CatalogService;
import io.ddd4j.boot.sample.trade.domain.goods.query.GoodsSpuQuery;
import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.BizRuntimeException;

import java.util.NoSuchElementException;

/**
 * 示例内的同步调用入口。批量导入预览商品名时，租户不可见与不存在使用同一错误码。
 * HTTP 控制器保留自身的状态码契约。
 */
@CatchAndLog
public class CatalogNameLookup {
    private final CatalogService catalog;

    /**
     * 创建商品名查询入口。
     *
     * @param catalog 商品服务
     */
    public CatalogNameLookup(CatalogService catalog) {
        this.catalog = catalog;
    }

    /**
     * 在当前租户的可见范围内查询商品名。
     *
     * @param tenant 已认证的租户标识
     * @param code 商品编码
     * @return 成功时返回商品名称，查不到时由代理返回业务码 41001
     */
    public R<String> lookup(String tenant, String code) {
        try {
            return R.ok(catalog.goods(new GoodsSpuQuery(tenant, code)).getSpuName());
        } catch (NoSuchElementException missing) {
            throw new BizRuntimeException(41001, "商品不存在", missing);
        }
    }
}
