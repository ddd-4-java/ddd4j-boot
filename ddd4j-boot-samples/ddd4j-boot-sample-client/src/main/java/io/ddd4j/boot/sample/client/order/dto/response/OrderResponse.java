package io.ddd4j.boot.sample.client.order.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>订单详情包含订单标识、业务状态、成交金额、收货地址及商品明细。</p>
 */
@Schema(description = "订单信息")
public class OrderResponse implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 用于按 ID 查询、支付、发货等操作的订单标识。 */
    @Schema(description = "订单ID", example = "1")
    private Long id;

    /** 用于按业务编号查询订单的文本标识。 */
    @Schema(description = "订单号", example = "ORD202412011200001234")
    private String orderNo;

    /** 创建该订单的用户标识。 */
    @Schema(description = "用户ID", example = "1001")
    private Long userId;

    /** 订单当前所处的业务状态，例如 {@code PAID}。 */
    @Schema(description = "订单状态", example = "PENDING",
            allowableValues = {"PENDING", "PAID", "SHIPPED", "DELIVERED", "COMPLETED", "CANCELLED"})
    private String status;

    /** 面向用户展示的状态名称，例如待支付。 */
    @Schema(description = "订单状态描述", example = "待支付")
    private String statusDescription;

    /** 全部明细的合计金额，币种见 {@link #getCurrency()}。 */
    @Schema(description = "订单总金额（元）", example = "8999.00")
    private BigDecimal totalAmount;

    /** 表示订单总金额的货币代码，例如 {@code CNY}。 */
    @Schema(description = "货币类型", example = "CNY")
    private String currency;

    /** 订单保存的收货地行政区划及详细投递信息。 */
    @Schema(description = "收货地址")
    private AddressResponse shippingAddress;

    /** 买家下单时填写的附加说明。 */
    @Schema(description = "备注", example = "请尽快发货")
    private String remark;

    /** 订单完成支付的时间，未支付时可为空。 */
    @Schema(description = "支付时间")
    private LocalDateTime paidTime;

    /** 订单发出商品的时间，未发货时可为空。 */
    @Schema(description = "发货时间")
    private LocalDateTime shippedTime;

    /** 订单确认收货的时间，未收货时可为空。 */
    @Schema(description = "送达时间")
    private LocalDateTime deliveredTime;

    /** 服务端返回的订单创建时间。 */
    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    /** 服务端返回的最近一次更新时间。 */
    @Schema(description = "更新时间")
    private LocalDateTime updatedAt;

    /** 该订单包含的商品、购买数量及成交金额明细。 */
    @Schema(description = "订单项列表")
    private List<OrderItemResponse> items;

    /**
     * <p>读取订单 ID。</p>
     *
     * @return {@code Long} 用于按 ID 查询、支付、发货等操作的订单标识
     */
    public Long getId() {
        return id;
    }

    /**
     * <p>设置订单 ID。</p>
     *
     * @param id {@code Long} 用于按 ID 查询、支付、发货等操作的订单标识
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * <p>读取订单号。</p>
     *
     * @return {@code String} 用于按业务编号查询订单的文本标识
     */
    public String getOrderNo() {
        return orderNo;
    }

    /**
     * <p>设置订单号。</p>
     *
     * @param orderNo {@code String} 用于按业务编号查询订单的文本标识
     */
    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    /**
     * <p>读取下单用户 ID。</p>
     *
     * @return {@code Long} 创建该订单的用户标识
     */
    public Long getUserId() {
        return userId;
    }

    /**
     * <p>设置下单用户 ID。</p>
     *
     * @param userId {@code Long} 创建该订单的用户标识
     */
    public void setUserId(Long userId) {
        this.userId = userId;
    }

    /**
     * <p>读取订单状态代码。</p>
     *
     * @return {@code String} 订单当前所处的业务状态，例如 {@code PAID}
     */
    public String getStatus() {
        return status;
    }

    /**
     * <p>设置订单状态代码。</p>
     *
     * @param status {@code String} 订单当前所处的业务状态，例如 {@code PAID}
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * <p>读取订单状态说明。</p>
     *
     * @return {@code String} 面向用户展示的状态名称，例如待支付
     */
    public String getStatusDescription() {
        return statusDescription;
    }

    /**
     * <p>设置订单状态说明。</p>
     *
     * @param statusDescription {@code String} 面向用户展示的状态名称，例如待支付
     */
    public void setStatusDescription(String statusDescription) {
        this.statusDescription = statusDescription;
    }

    /**
     * <p>读取订单总金额。</p>
     *
     * @return {@code BigDecimal} 全部明细的合计金额，币种见 {@link #getCurrency()}
     */
    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    /**
     * <p>设置订单总金额。</p>
     *
     * @param totalAmount {@code BigDecimal} 全部明细的合计金额，币种见 {@link #getCurrency()}
     */
    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    /**
     * <p>读取订单币种。</p>
     *
     * @return {@code String} 表示订单总金额的货币代码，例如 {@code CNY}
     */
    public String getCurrency() {
        return currency;
    }

    /**
     * <p>设置订单币种。</p>
     *
     * @param currency {@code String} 表示订单总金额的货币代码，例如 {@code CNY}
     */
    public void setCurrency(String currency) {
        this.currency = currency;
    }

    /**
     * <p>读取收货地址。</p>
     *
     * @return {@code AddressResponse} 订单保存的收货地行政区划及详细投递信息
     */
    public AddressResponse getShippingAddress() {
        return shippingAddress;
    }

    /**
     * <p>设置收货地址。</p>
     *
     * @param shippingAddress {@code AddressResponse} 订单保存的收货地行政区划及详细投递信息
     */
    public void setShippingAddress(AddressResponse shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    /**
     * <p>读取订单备注。</p>
     *
     * @return {@code String} 买家下单时填写的附加说明
     */
    public String getRemark() {
        return remark;
    }

    /**
     * <p>设置订单备注。</p>
     *
     * @param remark {@code String} 买家下单时填写的附加说明
     */
    public void setRemark(String remark) {
        this.remark = remark;
    }

    /**
     * <p>读取支付时间。</p>
     *
     * @return {@code LocalDateTime} 订单完成支付的时间，未支付时可为空
     */
    public LocalDateTime getPaidTime() {
        return paidTime;
    }

    /**
     * <p>设置支付时间。</p>
     *
     * @param paidTime {@code LocalDateTime} 订单完成支付的时间，未支付时可为空
     */
    public void setPaidTime(LocalDateTime paidTime) {
        this.paidTime = paidTime;
    }

    /**
     * <p>读取发货时间。</p>
     *
     * @return {@code LocalDateTime} 订单发出商品的时间，未发货时可为空
     */
    public LocalDateTime getShippedTime() {
        return shippedTime;
    }

    /**
     * <p>设置发货时间。</p>
     *
     * @param shippedTime {@code LocalDateTime} 订单发出商品的时间，未发货时可为空
     */
    public void setShippedTime(LocalDateTime shippedTime) {
        this.shippedTime = shippedTime;
    }

    /**
     * <p>读取收货时间。</p>
     *
     * @return {@code LocalDateTime} 订单确认收货的时间，未收货时可为空
     */
    public LocalDateTime getDeliveredTime() {
        return deliveredTime;
    }

    /**
     * <p>设置收货时间。</p>
     *
     * @param deliveredTime {@code LocalDateTime} 订单确认收货的时间，未收货时可为空
     */
    public void setDeliveredTime(LocalDateTime deliveredTime) {
        this.deliveredTime = deliveredTime;
    }

    /**
     * <p>读取订单创建时间。</p>
     *
     * @return {@code LocalDateTime} 服务端返回的订单创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * <p>设置订单创建时间。</p>
     *
     * @param createdAt {@code LocalDateTime} 服务端返回的订单创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * <p>读取订单更新时间。</p>
     *
     * @return {@code LocalDateTime} 服务端返回的最近一次更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * <p>设置订单更新时间。</p>
     *
     * @param updatedAt {@code LocalDateTime} 服务端返回的最近一次更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * <p>读取订单明细列表。</p>
     *
     * @return {@code List<OrderItemResponse>} 该订单包含的商品、购买数量及成交金额明细
     */
    public List<OrderItemResponse> getItems() {
        return items;
    }

    /**
     * <p>设置订单明细列表。</p>
     *
     * @param items {@code List<OrderItemResponse>} 该订单包含的商品、购买数量及成交金额明细
     */
    public void setItems(List<OrderItemResponse> items) {
        this.items = items;
    }

    /**
     * 地址信息。
     */
    @Schema(description = "地址信息")
    public static class AddressResponse implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 收货地址所属的省级行政区。 */
        @Schema(description = "省份", example = "广东省")
        private String province;
        /** 收货地址中的城市名称。 */
        @Schema(description = "城市", example = "深圳市")
        private String city;
        /** 城市下属的区、县等行政区划。 */
        @Schema(description = "区县", example = "南山区")
        private String district;
        /** 街道、楼栋和门牌等投递信息。 */
        @Schema(description = "详细地址", example = "科技园南区")
        private String detail;
        /** 与收货地址对应的邮政编码。 */
        @Schema(description = "邮编", example = "518000")
        private String zipCode;
        /** 服务端拼接省、市、区县和详细地址后的展示文本。 */
        @Schema(description = "完整地址", example = "广东省深圳市南山区科技园南区")
        private String fullAddress;

        /**
         * <p>读取收货省份。</p>
         *
         * @return {@code String} 收货地址所属的省级行政区
         */
        public String getProvince() {
            return province;
        }

        /**
         * <p>设置收货省份。</p>
         *
         * @param province {@code String} 收货地址所属的省级行政区
         */
        public void setProvince(String province) {
            this.province = province;
        }

        /**
         * <p>读取收货城市。</p>
         *
         * @return {@code String} 收货地址中的城市名称
         */
        public String getCity() {
            return city;
        }

        /**
         * <p>设置收货城市。</p>
         *
         * @param city {@code String} 收货地址中的城市名称
         */
        public void setCity(String city) {
            this.city = city;
        }

        /**
         * <p>读取收货区县。</p>
         *
         * @return {@code String} 城市下属的区、县等行政区划
         */
        public String getDistrict() {
            return district;
        }

        /**
         * <p>设置收货区县。</p>
         *
         * @param district {@code String} 城市下属的区、县等行政区划
         */
        public void setDistrict(String district) {
            this.district = district;
        }

        /**
         * <p>读取详细收货地址。</p>
         *
         * @return {@code String} 街道、楼栋和门牌等投递信息
         */
        public String getDetail() {
            return detail;
        }

        /**
         * <p>设置详细收货地址。</p>
         *
         * @param detail {@code String} 街道、楼栋和门牌等投递信息
         */
        public void setDetail(String detail) {
            this.detail = detail;
        }

        /**
         * <p>读取收货地邮编。</p>
         *
         * @return {@code String} 与收货地址对应的邮政编码
         */
        public String getZipCode() {
            return zipCode;
        }

        /**
         * <p>设置收货地邮编。</p>
         *
         * @param zipCode {@code String} 与收货地址对应的邮政编码
         */
        public void setZipCode(String zipCode) {
            this.zipCode = zipCode;
        }

        /**
         * <p>读取完整收货地址。</p>
         *
         * @return {@code String} 服务端拼接省、市、区县和详细地址后的展示文本
         */
        public String getFullAddress() {
            return fullAddress;
        }

        /**
         * <p>设置完整收货地址。</p>
         *
         * @param fullAddress {@code String} 服务端拼接省、市、区县和详细地址后的展示文本
         */
        public void setFullAddress(String fullAddress) {
            this.fullAddress = fullAddress;
        }
    }

    /**
     * 订单项信息。
     */
    @Schema(description = "订单项信息")
    public static class OrderItemResponse implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 订单中这一行明细的标识。 */
        @Schema(description = "订单项ID", example = "1")
        private Long id;
        /** 该明细对应的商品标识。 */
        @Schema(description = "商品ID", example = "P001")
        private String productId;
        /** 订单中记录的商品展示名称。 */
        @Schema(description = "商品名称", example = "iPhone 15 Pro")
        private String productName;
        /** 本行商品的购买件数。 */
        @Schema(description = "数量", example = "1")
        private Integer quantity;
        /** 本行每件商品的成交金额。 */
        @Schema(description = "单价", example = "8999.00")
        private BigDecimal unitPrice;
        /** 本行商品的成交单价乘以购买数量所得的金额。 */
        @Schema(description = "总价", example = "8999.00")
        private BigDecimal totalPrice;
        /** 本行单价和小计使用的货币代码。 */
        @Schema(description = "货币类型", example = "CNY")
        private String currency;

        /**
         * <p>读取明细 ID。</p>
         *
         * @return {@code Long} 订单中这一行明细的标识
         */
        public Long getId() {
            return id;
        }

        /**
         * <p>设置明细 ID。</p>
         *
         * @param id {@code Long} 订单中这一行明细的标识
         */
        public void setId(Long id) {
            this.id = id;
        }

        /**
         * <p>读取商品 ID。</p>
         *
         * @return {@code String} 该明细对应的商品标识
         */
        public String getProductId() {
            return productId;
        }

        /**
         * <p>设置商品 ID。</p>
         *
         * @param productId {@code String} 该明细对应的商品标识
         */
        public void setProductId(String productId) {
            this.productId = productId;
        }

        /**
         * <p>读取商品名称。</p>
         *
         * @return {@code String} 订单中记录的商品展示名称
         */
        public String getProductName() {
            return productName;
        }

        /**
         * <p>设置商品名称。</p>
         *
         * @param productName {@code String} 订单中记录的商品展示名称
         */
        public void setProductName(String productName) {
            this.productName = productName;
        }

        /**
         * <p>读取购买数量。</p>
         *
         * @return {@code Integer} 本行商品的购买件数
         */
        public Integer getQuantity() {
            return quantity;
        }

        /**
         * <p>设置购买数量。</p>
         *
         * @param quantity {@code Integer} 本行商品的购买件数
         */
        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        /**
         * <p>读取成交单价。</p>
         *
         * @return {@code BigDecimal} 本行每件商品的成交金额
         */
        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        /**
         * <p>设置成交单价。</p>
         *
         * @param unitPrice {@code BigDecimal} 本行每件商品的成交金额
         */
        public void setUnitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        /**
         * <p>读取明细小计。</p>
         *
         * @return {@code BigDecimal} 本行商品的成交单价乘以购买数量所得的金额
         */
        public BigDecimal getTotalPrice() {
            return totalPrice;
        }

        /**
         * <p>设置明细小计。</p>
         *
         * @param totalPrice {@code BigDecimal} 本行商品的成交单价乘以购买数量所得的金额
         */
        public void setTotalPrice(BigDecimal totalPrice) {
            this.totalPrice = totalPrice;
        }

        /**
         * <p>读取明细币种。</p>
         *
         * @return {@code String} 本行单价和小计使用的货币代码
         */
        public String getCurrency() {
            return currency;
        }

        /**
         * <p>设置明细币种。</p>
         *
         * @param currency {@code String} 本行单价和小计使用的货币代码
         */
        public void setCurrency(String currency) {
            this.currency = currency;
        }
    }
}
