package io.ddd4j.boot.sample.reactive;

import com.fasterxml.jackson.databind.JsonNode;
import io.ddd4j.annotation.api.RawResponse;
import io.ddd4j.boot.sample.trade.adapter.http.endpoint.ReactiveCatalogApi;
import io.ddd4j.boot.sample.trade.bootstrap.ReactiveCatalogRuntime;
import io.ddd4j.core.cqrs.command.CommandBus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** 复用七个交易路由的请求绑定。仅此路径的订单查询读取按租户隔离的投影。 */
@RestController
@RequestMapping(path = "/orders/catalog", produces = MediaType.APPLICATION_JSON_VALUE)
public class ReactiveCqrsController extends ReactiveCatalogTradeController {
    /**
     * 投影由本控制器持有，普通 /api 查询仍直接读取已提交的订单。
     *
     * @param transactions 与普通交易共享的入口
     * @param bus 已收集响应式命令执行器的 Boot 命令总线
     */
    public ReactiveCqrsController(ReactiveCatalogApi transactions, CommandBus bus) {
        super(ReactiveCatalogRuntime.cqrs(transactions, ignored -> bus));
    }

    /**
     * 从当前租户已提交的订单及成交明细重建读模型。
     *
     * @param tenant 请求租户
     * @param code 租户内订单编号
     * @return 重建后的订单快照或共享端点给出的错误状态
     */
    @RawResponse
    @PostMapping("/projections/orders/{code}")
    public Mono<ResponseEntity<JsonNode>> project(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code) {
        return respond(api.project(tenant, code));
    }
}
