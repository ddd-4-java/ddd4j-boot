package io.ddd4j.boot.sample.order.application.command;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;


import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 创建订单命令（Command）
 *
 * <p>遵循CQRS模式，用于创建订单的写操作。
 * 命令对象包含创建订单所需的所有信息，由接口层传入应用层。</p>
 *
 * <p>命令对象的特点</p>
 * <ul>
 *   <li>不可变（建议使用final字段）</li>
 *   <li>包含验证规则</li>
 *   <li>表达用户意图</li>
 * </ul>
 *
 * @author DDD4J
 * @since 1.0.0
 */
@Schema(description = "创建订单请求")

public class CreateOrderCommand implements Serializable {

    private static final long serialVersionUID = 1L;
    /** 用户标识。 */

    @Schema(description = "用户ID", example = "1001", required = true)
    @NotNull(message = "用户ID不能为空")
    private Long userId;
    /** 收货地址。 */

    @Schema(description = "收货地址", required = true)
    @NotNull(message = "收货地址不能为空")
    @Valid
    private AddressCommand shippingAddress;
    /** 订单备注。 */

    @Schema(description = "备注", example = "请尽快发货")
    private String remark;
    /** 订单明细集合。 */

    @Schema(description = "订单项列表", required = true)
    @NotEmpty(message = "订单项不能为空")
    @Valid
    private List<OrderItemCommand> items;

    /**
     * 订单项命令
     * 创建订单时包含的商品项信息
     */
    @Schema(description = "订单项信息")

    public static class OrderItemCommand implements Serializable {

        private static final long serialVersionUID = 1L;
        /** 商品标识。 */
        @Schema(description = "商品ID", example = "P001", required = true)
        @NotNull(message = "商品ID不能为空")
        private String productId;
        /** 商品名称。 */

        @Schema(description = "商品名称", example = "iPhone 15 Pro")
        private String productName;
        /** 购买数量。 */

        @Schema(description = "数量", example = "1", required = true)
        @NotNull(message = "数量不能为空")
        @Positive(message = "数量必须大于0")
        private Integer quantity;
        /** 商品单价。 */

        @Schema(description = "单价", example = "8999.00", required = true)
        @NotNull(message = "单价不能为空")
        private BigDecimal unitPrice;
        /** 币种。 */

        @Schema(description = "货币类型", example = "CNY")
        private String currency;


        /** {@return 商品标识} */
        public String getProductId() {
            return productId;
        }

        /**
         * 设置商品标识。
         * @param productId 商品标识
         */
        public void setProductId(String productId) {
            this.productId = productId;
        }

        /** {@return 商品名称} */
        public String getProductName() {
            return productName;
        }

        /**
         * 设置商品名称。
         * @param productName 商品名称
         */
        public void setProductName(String productName) {
            this.productName = productName;
        }

        /** {@return 购买数量} */
        public Integer getQuantity() {
            return quantity;
        }

        /**
         * 设置购买数量。
         * @param quantity 购买数量
         */
        public void setQuantity(Integer quantity) {
            this.quantity = quantity;
        }

        /** {@return 商品单价} */
        public BigDecimal getUnitPrice() {
            return unitPrice;
        }

        /**
         * 设置商品单价。
         * @param unitPrice 商品单价
         */
        public void setUnitPrice(BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        /** {@return 币种} */
        public String getCurrency() {
            return currency;
        }

        /**
         * 设置币种。
         * @param currency 币种
         */
        public void setCurrency(String currency) {
            this.currency = currency;
        }
    }

    /**
     * 地址命令
     * 创建订单时的收货地址信息
     */
    @Schema(description = "地址信息")

    public static class AddressCommand implements Serializable {

        private static final long serialVersionUID = 1L;
        /** 省份。 */
        @Schema(description = "省份", example = "广东省", required = true)
        @NotNull(message = "省份不能为空")
        private String province;
        /** 城市。 */

        @Schema(description = "城市", example = "深圳市", required = true)
        @NotNull(message = "城市不能为空")
        private String city;
        /** 区县。 */

        @Schema(description = "区县", example = "南山区")
        private String district;
        /** 详细地址。 */

        @Schema(description = "详细地址", example = "科技园南区")
        private String detail;
        /** 邮政编码。 */

        @Schema(description = "邮编", example = "518000")
        private String zipCode;


        /** {@return 省份} */
        public String getProvince() {
            return province;
        }

        /**
         * 设置省份。
         * @param province 省份
         */
        public void setProvince(String province) {
            this.province = province;
        }

        /** {@return 城市} */
        public String getCity() {
            return city;
        }

        /**
         * 设置城市。
         * @param city 城市
         */
        public void setCity(String city) {
            this.city = city;
        }

        /** {@return 区县} */
        public String getDistrict() {
            return district;
        }

        /**
         * 设置区县。
         * @param district 区县
         */
        public void setDistrict(String district) {
            this.district = district;
        }

        /** {@return 详细地址} */
        public String getDetail() {
            return detail;
        }

        /**
         * 设置详细地址。
         * @param detail 详细地址
         */
        public void setDetail(String detail) {
            this.detail = detail;
        }

        /** {@return 邮政编码} */
        public String getZipCode() {
            return zipCode;
        }

        /**
         * 设置邮政编码。
         * @param zipCode 邮政编码
         */
        public void setZipCode(String zipCode) {
            this.zipCode = zipCode;
        }
    }


    /** {@return 用户标识} */
    public Long getUserId() {
        return userId;
    }

    /**
     * 设置用户标识。
     * @param userId 用户标识
     */
    public void setUserId(Long userId) {
        this.userId = userId;
    }

    /** {@return 收货地址} */
    public AddressCommand getShippingAddress() {
        return shippingAddress;
    }

    /**
     * 设置收货地址。
     * @param shippingAddress 收货地址
     */
    public void setShippingAddress(AddressCommand shippingAddress) {
        this.shippingAddress = shippingAddress;
    }

    /** {@return 订单备注} */
    public String getRemark() {
        return remark;
    }

    /**
     * 设置订单备注。
     * @param remark 订单备注
     */
    public void setRemark(String remark) {
        this.remark = remark;
    }

    /** {@return 订单明细集合} */
    public List<OrderItemCommand> getItems() {
        return items;
    }

    /**
     * 设置订单明细集合。
     * @param items 订单明细集合
     */
    public void setItems(List<OrderItemCommand> items) {
        this.items = items;
    }
}
