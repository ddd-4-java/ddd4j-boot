package io.ddd4j.boot.sample.client.order.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * <p>创建订单时提交下单用户、收货地址及至少一行商品明细。地址和明细参与级联校验。</p>
 */
@Schema(description = "创建订单请求")
public class CreateOrderRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 订单所属用户的必填标识。 */
    @Schema(description = "用户ID", example = "1001", required = true)
    @NotNull(message = "用户ID不能为空")
    private Long userId;

    /** 下单时必填的收货地址，提交时一并校验省份和城市。 */
    @Schema(description = "收货地址", required = true)
    @NotNull(message = "收货地址不能为空")
    @Valid
    private AddressRequest shippingAddress;

    /** 买家提交给商家的可选说明。 */
    @Schema(description = "备注", example = "请尽快发货")
    private String remark;

    /** 至少包含一项商品的订单明细列表。 */
    @Schema(description = "订单项列表", required = true)
    @NotEmpty(message = "订单项不能为空")
    @Valid
    private List<OrderItemRequest> items;

    /**
     * <p>读取下单用户 ID。</p>
     *
     * @return {@code Long} 订单所属用户的必填标识
     */
    public Long getUserId() {
        return userId;
    }

    /**
     * <p>设置下单用户 ID。</p>
     *
     * @param userId {@code Long} 订单所属用户的必填标识
     */
    public void setUserId(Long userId) {
        this.userId = userId;
    }

    /**
     * <p>读取订单收货地址。</p>
     *
     * @return {@code AddressRequest} 下单时必填的收货地址，提交时一并校验省份和城市
     */
    public AddressRequest getShippingAddress() {
        return shippingAddress;
    }

    /**
     * <p>设置订单收货地址。</p>
     *
     * @param shippingAddress {@code AddressRequest} 下单时必填的收货地址，提交时一并校验省份和城市
     */
    public void setShippingAddress(AddressRequest shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    /**
     * <p>读取订单备注。</p>
     *
     * @return {@code String} 买家提交给商家的可选说明
     */
    public String getRemark() {
        return remark;
    }

    /**
     * <p>设置订单备注。</p>
     *
     * @param remark {@code String} 买家提交给商家的可选说明
     */
    public void setRemark(String remark) {
        this.remark = remark;
    }

    /**
     * <p>读取待购买的商品明细。</p>
     *
     * @return {@code List<OrderItemRequest>} 至少包含一项商品的订单明细列表
     */
    public List<OrderItemRequest> getItems() {
        return items;
    }

    /**
     * <p>设置待购买的商品明细。</p>
     *
     * @param items {@code List<OrderItemRequest>} 至少包含一项商品的订单明细列表
     */
    public void setItems(List<OrderItemRequest> items) {
        this.items = items;
    }

    /**
     * 订单项请求。
     */
    @Schema(description = "订单项信息")
    public static class OrderItemRequest implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 标识本行所购商品的必填编码。 */
        @Schema(description = "商品ID", example = "P001", required = true)
        @NotNull(message = "商品ID不能为空")
        private String productId;

        /** 下单时记录的商品展示名称。 */
        @Schema(description = "商品名称", example = "iPhone 15 Pro")
        private String productName;

        /** 本行商品的购买件数，必须大于零。 */
        @Schema(description = "数量", example = "1", required = true)
        @NotNull(message = "数量不能为空")
        @Positive(message = "数量必须大于0")
        private Integer quantity;

        /** 每件商品的价格，币种由 {@link #getCurrency()} 指定。 */
        @Schema(description = "单价", example = "8999.00", required = true)
        @NotNull(message = "单价不能为空")
        private BigDecimal unitPrice;

        /** 单价使用的货币代码，默认值为 {@code CNY}。 */
        @Schema(description = "货币类型", example = "CNY", defaultValue = "CNY")
        private String currency = "CNY";

        /**
         * <p>读取商品 ID。</p>
         *
         * @return {@code String} 标识本行所购商品的必填编码
         */
        public String getProductId() {
            return productId;
        }

        /**
         * <p>设置商品 ID。</p>
         *
         * @param productId {@code String} 标识本行所购商品的必填编码
         */
        public void setProductId(String productId) {
            this.productId = productId;
        }

        /**
         * <p>读取商品名称。</p>
         *
         * @return {@code String} 下单时记录的商品展示名称
         */
        public String getProductName() {
            return productName;
        }

        /**
         * <p>设置商品名称。</p>
         *
         * @param productName {@code String} 下单时记录的商品展示名称
         */
        public void setProductName(String productName) {
            this.productName = productName;
        }

        /**
         * <p>读取购买数量。</p>
         *
         * @return {@code Integer} 本行商品的购买件数，必须大于零
         */
        public Integer getQuantity() {
            return quantity;
        }

        /**
         * <p>设置购买数量。</p>
         *
         * @param quantity {@code Integer} 本行商品的购买件数，必须大于零
         */
        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        /**
         * <p>读取商品单价。</p>
         *
         * @return {@code BigDecimal} 每件商品的价格，币种由 {@link #getCurrency()} 指定
         */
        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        /**
         * <p>设置商品单价。</p>
         *
         * @param unitPrice {@code BigDecimal} 每件商品的价格，币种由 {@link #getCurrency()} 指定
         */
        public void setUnitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        /**
         * <p>读取单价币种。</p>
         *
         * @return {@code String} 单价使用的货币代码，默认值为 {@code CNY}
         */
        public String getCurrency() {
            return currency;
        }

        /**
         * <p>设置单价币种。</p>
         *
         * @param currency {@code String} 单价使用的货币代码，默认值为 {@code CNY}
         */
        public void setCurrency(String currency) {
            this.currency = currency;
        }
    }

    /**
     * 地址请求。
     */
    @Schema(description = "地址信息")
    public static class AddressRequest implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 收货地所属的省级行政区，创建订单时必填。 */
        @Schema(description = "省份", example = "广东省", required = true)
        @NotNull(message = "省份不能为空")
        private String province;

        /** 收货地所属的城市，创建订单时必填。 */
        @Schema(description = "城市", example = "深圳市", required = true)
        @NotNull(message = "城市不能为空")
        private String city;

        /** 收货地址中的区、县等行政区划。 */
        @Schema(description = "区县", example = "南山区")
        private String district;

        /** 街道、楼栋和门牌等投递信息。 */
        @Schema(description = "详细地址", example = "科技园南区")
        private String detail;

        /** 收货地址对应的邮政编码，保留前导零。 */
        @Schema(description = "邮编", example = "518000")
        private String zipCode;

        /**
         * <p>读取收货省份。</p>
         *
         * @return {@code String} 收货地所属的省级行政区，创建订单时必填
         */
        public String getProvince() {
            return province;
        }

        /**
         * <p>设置收货省份。</p>
         *
         * @param province {@code String} 收货地所属的省级行政区，创建订单时必填
         */
        public void setProvince(String province) {
            this.province = province;
        }

        /**
         * <p>读取收货城市。</p>
         *
         * @return {@code String} 收货地所属的城市，创建订单时必填
         */
        public String getCity() {
            return city;
        }

        /**
         * <p>设置收货城市。</p>
         *
         * @param city {@code String} 收货地所属的城市，创建订单时必填
         */
        public void setCity(String city) {
            this.city = city;
        }

        /**
         * <p>读取收货区县。</p>
         *
         * @return {@code String} 收货地址中的区、县等行政区划
         */
        public String getDistrict() {
            return district;
        }

        /**
         * <p>设置收货区县。</p>
         *
         * @param district {@code String} 收货地址中的区、县等行政区划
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
         * @return {@code String} 收货地址对应的邮政编码，保留前导零
         */
        public String getZipCode() {
            return zipCode;
        }

        /**
         * <p>设置收货地邮编。</p>
         *
         * @param zipCode {@code String} 收货地址对应的邮政编码，保留前导零
         */
        public void setZipCode(String zipCode) {
            this.zipCode = zipCode;
        }
    }
}
