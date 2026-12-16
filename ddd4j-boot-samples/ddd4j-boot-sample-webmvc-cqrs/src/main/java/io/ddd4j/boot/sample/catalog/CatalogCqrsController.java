package io.ddd4j.boot.sample.catalog;

import io.ddd4j.annotation.api.ApiOperationLog;
import io.ddd4j.annotation.api.ApiModule;
import io.ddd4j.annotation.BusinessType;
import io.ddd4j.core.api.R;
import io.ddd4j.boot.sample.trade.client.vo.GoodsSpuVO;
import io.ddd4j.boot.sample.trade.client.vo.TradeOrderVO;
import io.ddd4j.boot.sample.trade.app.rbac.TradePermission;
import io.ddd4j.boot.sample.trade.app.rbac.TradeAction;
import io.ddd4j.boot.sample.trade.adapter.http.endpoint.CatalogCqrs;
import io.ddd4j.boot.sample.trade.adapter.http.response.Reply;
import io.ddd4j.boot.sample.trade.client.command.CreateGoodsSpuCmd;
import io.ddd4j.boot.sample.trade.client.command.PlaceTradeOrderCmd;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static io.ddd4j.boot.sample.trade.adapter.http.spring.TradeResponses.respond;

/** 通过命令总线处理写入，投影由独立接口推进。 */
@ApiModule(module = "trade", business = "商品交易")
@RestController
@RequestMapping(path = "/orders/catalog", produces = "application/json")
public class CatalogCqrsController {
    private final CatalogCqrs catalog;

    /**
     * 新建商品与初始规格。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @param input 创建命令
     * @return 保留交易状态码的业务响应
     */
    @ApiOperationLog(opt = BusinessType.INSERT, business = "商品建档")
    @TradePermission(TradeAction.GOODS_CREATE)
    @PostMapping("/goods/{code}")
    public ResponseEntity<R<GoodsSpuVO>> createGoods(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code, @RequestBody CreateGoodsSpuCmd input) {
        Reply reply = catalog.createGoods(tenant, code, input);
        return respond(reply, GoodsSpuVO.class);
    }

    /**
     * 读取租户下的商品。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @return 保留交易状态码的业务响应
     */
    @TradePermission(TradeAction.GOODS_QUERY)
    @GetMapping("/goods/{code}")
    public ResponseEntity<R<GoodsSpuVO>> goods(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code) {
        Reply reply = catalog.goods(tenant, code);
        return respond(reply, GoodsSpuVO.class);
    }

    /**
     * 锁定成交快照并创建订单。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @param input 创建命令
     * @return 保留交易状态码的业务响应
     */
    @ApiOperationLog(opt = BusinessType.INSERT, business = "下单")
    @TradePermission(TradeAction.ORDER_CREATE)
    @PostMapping("/orders/{code}")
    public ResponseEntity<R<TradeOrderVO>> placeOrder(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code, @RequestBody PlaceTradeOrderCmd input) {
        Reply reply = catalog.placeOrder(tenant, code, input);
        return respond(reply, TradeOrderVO.class);
    }

    /**
     * 校验幂等键并确认支付。
     *
     * @param tenant 请求租户
     * @param orderNo 订单号
     * @param body 交易请求体
     * @param idempotencyKey 支付幂等键
     * @return 保留交易状态码的业务响应
     */
    @ApiOperationLog(opt = BusinessType.UPDATE, business = "支付确认")
    @TradePermission(TradeAction.ORDER_PAY)
    @PostMapping("/orders/{orderNo}/payment")
    public ResponseEntity<R<TradeOrderVO>> confirmPayment(@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("orderNo") String orderNo, @RequestBody String body) {
        Reply reply = catalog.confirmPayment(idempotencyKey, tenant, orderNo, body);
        return respond(reply, TradeOrderVO.class);
    }

    /**
     * 取消尚未支付的订单。
     *
     * @param tenant 请求租户
     * @param orderNo 订单号
     * @return 保留交易状态码的业务响应
     */
    @ApiOperationLog(opt = BusinessType.UPDATE, business = "取消订单")
    @TradePermission(TradeAction.ORDER_CANCEL)
    @PostMapping("/orders/{orderNo}/cancel")
    public ResponseEntity<R<TradeOrderVO>> cancelOrder(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("orderNo") String orderNo) {
        Reply reply = catalog.cancelOrder(tenant, orderNo);
        return respond(reply, TradeOrderVO.class);
    }

    /**
     * 完成已付款订单的履约。
     *
     * @param tenant 请求租户
     * @param orderNo 订单号
     * @return 保留交易状态码的业务响应
     */
    @ApiOperationLog(opt = BusinessType.UPDATE, business = "确认履约")
    @TradePermission(TradeAction.ORDER_FULFILL)
    @PostMapping("/orders/{orderNo}/fulfill")
    public ResponseEntity<R<TradeOrderVO>> fulfillOrder(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("orderNo") String orderNo) {
        Reply reply = catalog.fulfillOrder(tenant, orderNo);
        return respond(reply, TradeOrderVO.class);
    }

    /**
     * 查询订单视图。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @return 保留交易状态码的业务响应
     */
    @TradePermission(TradeAction.ORDER_QUERY)
    @GetMapping("/orders/{code}")
    public ResponseEntity<R<TradeOrderVO>> order(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code) {
        Reply reply = catalog.order(tenant, code);
        return respond(reply, TradeOrderVO.class);
    }

    /**
     * 根据已提交的订单推进读模型。
     *
     * @param tenant 请求租户
     * @param code 租户内业务编码
     * @return 保留交易状态码的业务响应
     */
    @TradePermission(TradeAction.ORDER_CREATE)
    @PostMapping("/projections/orders/{code}")
    public ResponseEntity<R<TradeOrderVO>> project(@RequestHeader("X-Tenant-Id") String tenant,
            @PathVariable("code") String code) {
        Reply reply = catalog.project(tenant, code);
        return respond(reply, TradeOrderVO.class);
    }

    /**
     * 通过交易端点提交命令并查询订单投影。
     *
     * @param catalog 共享的交易命令与查询端点
     */
    public CatalogCqrsController(final CatalogCqrs catalog) {
        this.catalog = catalog;
    }
}
