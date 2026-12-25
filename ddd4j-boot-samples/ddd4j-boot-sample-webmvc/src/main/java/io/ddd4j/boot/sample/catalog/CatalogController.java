package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.adapter.http.spring.CatalogCache;
import io.ddd4j.boot.sample.trade.adapter.http.spring.SpringCatalogController;
import io.ddd4j.boot.sample.trade.app.CatalogService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 商品、订单、支付、取消、履约与共享 Spring MVC 示例使用同一份契约。 */
@RestController
@RequestMapping(path = "/api", produces = "application/json")
public class CatalogController extends SpringCatalogController {
    /**
     * 绑定共享交易服务和按租户隔离的缓存。
     *
     * @param service 商品订单应用服务
     * @param cache 商品详情缓存
     */
    public CatalogController(CatalogService service, CatalogCache cache) {
        super(service, cache);
    }
}
