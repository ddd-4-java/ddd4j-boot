package io.ddd4j.boot.sample.reactive;

import com.fasterxml.jackson.databind.JsonNode;
import io.ddd4j.annotation.api.RawResponse;
import io.ddd4j.boot.sample.trade.adapter.http.endpoint.ReactiveCatalogApi;
import io.ddd4j.boot.sample.trade.adapter.http.response.Reply;
import io.ddd4j.boot.sample.trade.client.command.CreateGoodsSpuCmd;
import io.ddd4j.boot.sample.trade.client.command.PlaceTradeOrderCmd;
import io.ddd4j.boot.sample.trade.app.rbac.TradeAction;
import io.ddd4j.boot.sample.trade.app.rbac.TradePermission;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** 透传共享端点的状态和 JSON，不阻塞响应式线程。 */
@RestController
@RequestMapping(path = "/api", produces = MediaType.APPLICATION_JSON_VALUE)
public class ReactiveCatalogTradeController {
    /** 当前路由绑定的交易或投影端点。 */
    protected final ReactiveCatalogApi api;

    /**
     * 绑定响应式交易入口。
     *
     * @param api 响应式商品订单端点
     */
    public ReactiveCatalogTradeController(ReactiveCatalogApi api) {
        this.api = api;
    }

    /**
     * 保留共享交易端点返回的状态码与响应体。
     *
     * @param operation 在订阅时执行的交易
     * @return 当前请求的 HTTP 响应
     */
    protected static Mono<ResponseEntity<JsonNode>> respond(Mono<Reply> operation) {
        return operation.map(reply -> ResponseEntity.status(reply.getStatus()).body(reply.getPayload()));
    }

    /**
     * 新建商品与初始规格。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @param body 交易请求体
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.GOODS_CREATE)
    @PostMapping("/goods/{code}")
    public Mono<ResponseEntity<JsonNode>> createGoods(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code,
            @RequestBody CreateGoodsSpuCmd body) {
        return respond(api.createGoods(tenant, code, body));
    }

    /**
     * 读取租户下的商品。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.GOODS_QUERY)
    @GetMapping("/goods/{code}")
    public Mono<ResponseEntity<JsonNode>> goods(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code) {
        return respond(api.goods(tenant, code));
    }

    /**
     * 锁定成交快照并创建订单。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @param body 交易请求体
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.ORDER_CREATE)
    @PostMapping("/orders/{code}")
    public Mono<ResponseEntity<JsonNode>> placeOrder(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code,
            @RequestBody PlaceTradeOrderCmd body) {
        return respond(api.placeOrder(tenant, code, body));
    }

    /**
     * 校验幂等键并确认支付。
     *
     * @param tenant 请求租户
     * @param orderNo 订单号
     * @param body 交易请求体
     * @param idempotencyKey 支付幂等键
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.ORDER_PAY)
    @PostMapping("/orders/{orderNo}/payment")
    public Mono<ResponseEntity<JsonNode>> confirmPayment(@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("orderNo") String orderNo, @RequestBody JsonNode body) {
        return respond(api.confirmPayment(idempotencyKey, tenant, orderNo, body.toString()));
    }

    /**
     * 取消尚未支付的订单。
     *
     * @param tenant 请求租户
     * @param orderNo 订单号
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.ORDER_CANCEL)
    @PostMapping("/orders/{orderNo}/cancel")
    public Mono<ResponseEntity<JsonNode>> cancelOrder(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("orderNo") String orderNo) {
        return respond(api.cancelOrder(tenant, orderNo));
    }

    /**
     * 完成已付款订单的履约。
     *
     * @param tenant 请求租户
     * @param orderNo 订单号
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.ORDER_FULFILL)
    @PostMapping("/orders/{orderNo}/fulfill")
    public Mono<ResponseEntity<JsonNode>> fulfillOrder(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("orderNo") String orderNo) {
        return respond(api.fulfillOrder(tenant, orderNo));
    }

    /**
     * 查询订单视图。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @return 延迟执行的交易响应
     */
    @RawResponse
    @TradePermission(TradeAction.ORDER_QUERY)
    @GetMapping("/orders/{code}")
    public Mono<ResponseEntity<JsonNode>> order(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code) {
        return respond(api.order(tenant, code));
    }
}
