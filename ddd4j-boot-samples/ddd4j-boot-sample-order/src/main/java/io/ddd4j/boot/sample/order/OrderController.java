package io.ddd4j.boot.sample.order;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.fasterxml.jackson.annotation.JsonCreator;

import java.util.Objects;

import io.ddd4j.core.api.R;
import io.ddd4j.sample.order.application.AddOrderLineCommand;
import io.ddd4j.sample.order.application.CreateOrderCommand;
import io.ddd4j.sample.order.application.OrderApplicationService;
import io.ddd4j.sample.order.application.OrderReadModel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * 显式订单用例路由，不使用动态 {@code /{model}} MVC 入口。
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    /** 订单应用服务 */
    private final OrderApplicationService applicationService;

    /** 构造 OrderController 对象。
     * @param applicationService 订单应用服务 */
    public OrderController(OrderApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    /**
     * 创建订单。
     *
     * @param request 创建订单请求（订单号、买家ID、买家名称）
     * @return 订单读模型
     */
    @PostMapping
    public R<OrderReadModel> create(@Valid @RequestBody CreateOrderRequest request) {
        return R.ok(applicationService.find(applicationService.create(
                new CreateOrderCommand(request.orderNo(), request.buyerId(), request.buyerName())).id()));
    }

    /**
     * 为订单追加明细行。
     *
     * @param orderId 订单ID
     * @param request 追加明细请求（商品ID、商品名称、数量、单价）
     * @return 更新后的订单读模型
     */
    @PostMapping("/{orderId}/lines")
    public R<OrderReadModel> addLine(@PathVariable String orderId, @Valid @RequestBody AddOrderLineRequest request) {
        applicationService.addLine(new AddOrderLineCommand(orderId, request.goodsId(), request.goodsName(),
                request.quantity(), request.unitPrice()));
        return R.ok(applicationService.find(orderId));
    }

    /**
     * 支付订单（携带幂等键，未提供时自动生成 UUID）。
     *
     * @param orderId 订单ID
     * @param idempotencyKey 幂等键（请求头 Idempotency-Key，可选）
     * @return 支付后的订单读模型
     */
    @PostMapping("/{orderId}/pay")
    public R<OrderReadModel> pay(@PathVariable String orderId,
                                 @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        String key = StringUtils.hasText(idempotencyKey) ? idempotencyKey : UUID.randomUUID().toString();
        applicationService.pay(orderId, key);
        return R.ok(applicationService.find(orderId));
    }

    /**
     * 取消订单。
     *
     * @param orderId 订单ID
     * @return 取消后的订单读模型
     */
    @PostMapping("/{orderId}/cancel")
    public R<OrderReadModel> cancel(@PathVariable String orderId) {
        applicationService.cancel(orderId);
        return R.ok(applicationService.find(orderId));
    }

    /**
     * 按订单ID查询订单读模型。
     *
     * @param orderId 订单ID
     * @return 订单读模型
     */
    @GetMapping("/{orderId}")
    public R<OrderReadModel> find(@PathVariable String orderId) {
        return R.ok(applicationService.find(orderId));
    }

    /**
     * 创建订单请求参数。
     *
     * 组件 orderNo：订单号
     * 组件 buyerId：买家ID
     * 组件 buyerName：买家名称
     */
    public final static class CreateOrderRequest {

        private static final long serialVersionUID = 0L;

        @NotBlank
        private final String orderNo;

        @NotBlank
        private final String buyerId;

        @NotBlank
        private final String buyerName;

        /**
         * 接收订单号和买家信息。
         *
         * @param orderNo 订单号
         * @param buyerId 买家标识
         * @param buyerName 买家姓名
         */
        @JsonCreator()
        public CreateOrderRequest(@NotBlank @JsonProperty("orderNo") String orderNo, @NotBlank @JsonProperty("buyerId") String buyerId, @NotBlank @JsonProperty("buyerName") String buyerName) {
            this.orderNo = orderNo;
            this.buyerId = buyerId;
            this.buyerName = buyerName;
        }

        /**
         * 读取订单号。
         *
         * @return 订单号
         */
        @NotBlank
        @JsonProperty("orderNo")
        public String orderNo() {
            return orderNo;
        }

        /**
         * 读取买家标识。
         *
         * @return 买家标识
         */
        @NotBlank
        @JsonProperty("buyerId")
        public String buyerId() {
            return buyerId;
        }

        /**
         * 读取买家姓名。
         *
         * @return 买家姓名
         */
        @NotBlank
        @JsonProperty("buyerName")
        public String buyerName() {
            return buyerName;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (Objects.isNull(obj) || getClass() != obj.getClass()) {
                return false;
            }
            CreateOrderRequest other = (CreateOrderRequest) obj;
            return Objects.equals(this.orderNo, other.orderNo) && Objects.equals(this.buyerId, other.buyerId) && Objects.equals(this.buyerName, other.buyerName);
        }

        @Override
        public int hashCode() {
            int result = 0;
            result = 31 * result + Objects.hashCode(orderNo);
            result = 31 * result + Objects.hashCode(buyerId);
            result = 31 * result + Objects.hashCode(buyerName);
            return result;
        }

        @Override
        public String toString() {
            return "CreateOrderRequest[orderNo=" + orderNo + ", buyerId=" + buyerId + ", buyerName=" + buyerName + "]";
        }
    }

    /**
     * 追加订单明细请求参数。
     *
     * 组件 goodsId：商品ID
     * 组件 goodsName：商品名称
     * 组件 quantity：数量（最小为 1）
     * 组件 unitPrice：单价（最小为 0.01）
     */
    public final static class AddOrderLineRequest {

        private static final long serialVersionUID = 0L;

        @NotBlank
        private final String goodsId;

        @NotBlank
        private final String goodsName;

        @Min(1)
        private final int quantity;

        @DecimalMin(value = "0.01")
        private final BigDecimal unitPrice;

        /**
         * 接收待加入订单的商品和报价。
         *
         * @param goodsId 商品标识
         * @param goodsName 商品名称
         * @param quantity 购买数量，必须大于零
         * @param unitPrice 商品单价
         */
        @JsonCreator()
        public AddOrderLineRequest(@NotBlank @JsonProperty("goodsId") String goodsId, @NotBlank @JsonProperty("goodsName") String goodsName, @Min(1) @JsonProperty("quantity") int quantity, @DecimalMin(value = "0.01") @JsonProperty("unitPrice") BigDecimal unitPrice) {
            this.goodsId = goodsId;
            this.goodsName = goodsName;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }

        /**
         * 读取商品标识。
         *
         * @return 商品标识
         */
        @NotBlank
        @JsonProperty("goodsId")
        public String goodsId() {
            return goodsId;
        }

        /**
         * 读取商品名称。
         *
         * @return 商品名称
         */
        @NotBlank
        @JsonProperty("goodsName")
        public String goodsName() {
            return goodsName;
        }

        /**
         * 读取购买数量。
         *
         * @return 购买数量
         */
        @Min(1)
        @JsonProperty("quantity")
        public int quantity() {
            return quantity;
        }

        /**
         * 读取商品单价。
         *
         * @return 商品单价
         */
        @DecimalMin(value = "0.01")
        @JsonProperty("unitPrice")
        public BigDecimal unitPrice() {
            return unitPrice;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (Objects.isNull(obj) || getClass() != obj.getClass()) {
                return false;
            }
            AddOrderLineRequest other = (AddOrderLineRequest) obj;
            return Objects.equals(this.goodsId, other.goodsId) && Objects.equals(this.goodsName, other.goodsName) && this.quantity == other.quantity && Objects.equals(this.unitPrice, other.unitPrice);
        }

        @Override
        public int hashCode() {
            int result = 0;
            result = 31 * result + Objects.hashCode(goodsId);
            result = 31 * result + Objects.hashCode(goodsName);
            result = 31 * result + Integer.hashCode(quantity);
            result = 31 * result + Objects.hashCode(unitPrice);
            return result;
        }

        @Override
        public String toString() {
            return "AddOrderLineRequest[goodsId=" + goodsId + ", goodsName=" + goodsName + ", quantity=" + quantity + ", unitPrice=" + unitPrice + "]";
        }
    }
}
