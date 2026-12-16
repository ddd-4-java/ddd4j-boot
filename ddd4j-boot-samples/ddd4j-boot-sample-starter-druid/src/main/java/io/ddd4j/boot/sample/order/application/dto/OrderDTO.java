package io.ddd4j.boot.sample.order.application.dto;

import io.ddd4j.boot.sample.order.domain.model.vo.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;


import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单数据传输对象（DTO）
 *
 * <p>用于应用层与接口层之间的数据传输，包含订单的完整信息。
 * 不包含领域逻辑，仅用于数据展示和传输。</p>
 *
 * <p>遵循DTO模式，将领域对象与接口层解耦，避免领域模型直接暴露给外部。</p>
 *
 * @author DDD4J
 * @since 1.0.0
 */
@Schema(description = "订单信息")

public class OrderDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 订单ID
     * 数据库主键，唯一标识一个订单
     */
    @Schema(description = "订单ID", example = "1", required = true)
    private Long id;

    /**
     * 订单号
     * 业务唯一标识，格式：ORD + 日期时间 + 随机数
     */
    @Schema(description = "订单号", example = "ORD202412011200001234", required = true)
    private String orderNo;

    /**
     * 用户ID
     * 订单所属用户的ID
     */
    @Schema(description = "用户ID", example = "1001", required = true)
    private Long userId;

    /**
     * 订单状态
     * PENDING-待支付, PAID-已支付, SHIPPED-已发货, DELIVERED-已送达, COMPLETED-已完成, CANCELLED-已取消
     */
    @Schema(description = "订单状态", example = "PENDING", required = true,
            allowableValues = {"PENDING", "PAID", "SHIPPED", "DELIVERED", "COMPLETED", "CANCELLED"})
    /** 状态。 */
    private OrderStatus status;

    /**
     * 订单状态描述
     * 订单状态的中文描述，用于前端展示
     */
    @Schema(description = "订单状态描述", example = "待支付")
    private String statusDescription;

    /**
     * 订单总金额
     * 订单所有商品的总金额，单位：元
     */
    @Schema(description = "订单总金额（元）", example = "8999.00", required = true)
    private java.math.BigDecimal totalAmount;

    /**
     * 货币类型
     * 订单金额的货币类型，默认：CNY（人民币）
     */
    @Schema(description = "货币类型", example = "CNY", defaultValue = "CNY")
    private String currency;

    /**
     * 收货地址
     * 订单的收货地址信息
     */
    @Schema(description = "收货地址")
    private AddressDTO shippingAddress;

    /**
     * 备注
     * 用户下单时的备注信息
     */
    @Schema(description = "备注", example = "请尽快发货")
    private String remark;

    /**
     * 支付时间
     * 订单支付完成的时间
     */
    @Schema(description = "支付时间", example = "2024-12-01T12:00:00")
    private LocalDateTime paidTime;

    /**
     * 发货时间
     * 订单发货的时间
     */
    @Schema(description = "发货时间", example = "2024-12-02T10:00:00")
    private LocalDateTime shippedTime;

    /**
     * 送达时间
     * 订单送达的时间
     */
    @Schema(description = "送达时间", example = "2024-12-03T15:00:00")
    private LocalDateTime deliveredTime;

    /**
     * 创建时间
     * 订单创建的时间
     */
    @Schema(description = "创建时间", example = "2024-12-01T10:00:00", required = true)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     * 订单最后更新的时间
     */
    @Schema(description = "更新时间", example = "2024-12-01T12:00:00", required = true)
    private LocalDateTime updatedAt;

    /**
     * 订单项列表
     * 订单包含的所有商品项
     */
    @Schema(description = "订单项列表", required = true)
    private List<OrderItemDTO> items;

    /**
     * 地址信息DTO
     * 用于传输订单的收货地址信息
     */
    @Schema(description = "地址信息")

    public static class AddressDTO implements Serializable {

        private static final long serialVersionUID = 1L;
        /** 省份。 */
        @Schema(description = "省份", example = "广东省")
        private String province;
        /** 城市。 */

        @Schema(description = "城市", example = "深圳市")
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
        /** 完整地址。 */

        @Schema(description = "完整地址", example = "广东省深圳市南山区科技园南区")
        private String fullAddress;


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

        /** {@return 完整地址} */
        public String getFullAddress() {
            return fullAddress;
        }

        /**
         * 设置完整地址。
         * @param fullAddress 完整地址
         */
        public void setFullAddress(String fullAddress) {
            this.fullAddress = fullAddress;
        }
    }

    /**
     * 订单项DTO
     * 用于传输订单项（商品）的详细信息
     */
    @Schema(description = "订单项信息")

    public static class OrderItemDTO implements Serializable {

        private static final long serialVersionUID = 1L;
        /** 实体标识。 */
        @Schema(description = "订单项ID", example = "1")
        private Long id;
        /** 商品标识。 */

        @Schema(description = "商品ID", example = "P001")
        private String productId;
        /** 商品名称。 */

        @Schema(description = "商品名称", example = "iPhone 15 Pro")
        private String productName;
        /** 购买数量。 */

        @Schema(description = "数量", example = "1")
        private Integer quantity;
        /** 商品单价。 */

        @Schema(description = "单价", example = "8999.00")
        private java.math.BigDecimal unitPrice;
        /** 明细总价。 */

        @Schema(description = "总价", example = "8999.00")
        private java.math.BigDecimal totalPrice;
        /** 币种。 */

        @Schema(description = "货币类型", example = "CNY")
        private String currency;


        /** {@return 实体标识} */
        public Long getId() {
            return id;
        }

        /**
         * 设置实体标识。
         * @param id 实体标识
         */
        public void setId(Long id) {
            this.id = id;
        }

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
        public java.math.BigDecimal getUnitPrice() {
            return unitPrice;
        }

        /**
         * 设置商品单价。
         * @param unitPrice 商品单价
         */
        public void setUnitPrice(java.math.BigDecimal unitPrice) {
            this.unitPrice = unitPrice;
        }

        /** {@return 明细总价} */
        public java.math.BigDecimal getTotalPrice() {
            return totalPrice;
        }

        /**
         * 设置明细总价。
         * @param totalPrice 明细总价
         */
        public void setTotalPrice(java.math.BigDecimal totalPrice) {
            this.totalPrice = totalPrice;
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


    /** {@return 实体标识} */
    public Long getId() {
        return id;
    }

    /**
     * 设置实体标识。
     * @param id 实体标识
     */
    public void setId(Long id) {
        this.id = id;
    }

    /** {@return 订单号} */
    public String getOrderNo() {
        return orderNo;
    }

    /**
     * 设置订单号。
     * @param orderNo 订单号
     */
    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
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

    /** {@return 状态} */
    public OrderStatus getStatus() {
        return status;
    }

    /**
     * 设置状态。
     * @param status 状态
     */
    public void setStatus(OrderStatus status) {
        this.status = status;
    }

    /** {@return 状态说明} */
    public String getStatusDescription() {
        return statusDescription;
    }

    /**
     * 设置状态说明。
     * @param statusDescription 状态说明
     */
    public void setStatusDescription(String statusDescription) {
        this.statusDescription = statusDescription;
    }

    /** {@return 订单总金额} */
    public java.math.BigDecimal getTotalAmount() {
        return totalAmount;
    }

    /**
     * 设置订单总金额。
     * @param totalAmount 订单总金额
     */
    public void setTotalAmount(java.math.BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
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

    /** {@return 收货地址} */
    public AddressDTO getShippingAddress() {
        return shippingAddress;
    }

    /**
     * 设置收货地址。
     * @param shippingAddress 收货地址
     */
    public void setShippingAddress(AddressDTO shippingAddress) {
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

    /** {@return 支付时间} */
    public LocalDateTime getPaidTime() {
        return paidTime;
    }

    /**
     * 设置支付时间。
     * @param paidTime 支付时间
     */
    public void setPaidTime(LocalDateTime paidTime) {
        this.paidTime = paidTime;
    }

    /** {@return 发货时间} */
    public LocalDateTime getShippedTime() {
        return shippedTime;
    }

    /**
     * 设置发货时间。
     * @param shippedTime 发货时间
     */
    public void setShippedTime(LocalDateTime shippedTime) {
        this.shippedTime = shippedTime;
    }

    /** {@return 签收时间} */
    public LocalDateTime getDeliveredTime() {
        return deliveredTime;
    }

    /**
     * 设置签收时间。
     * @param deliveredTime 签收时间
     */
    public void setDeliveredTime(LocalDateTime deliveredTime) {
        this.deliveredTime = deliveredTime;
    }

    /** {@return 创建时间} */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间。
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /** {@return 更新时间} */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间。
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /** {@return 订单明细集合} */
    public List<OrderItemDTO> getItems() {
        return items;
    }

    /**
     * 设置订单明细集合。
     * @param items 订单明细集合
     */
    public void setItems(List<OrderItemDTO> items) {
        this.items = items;
    }
}

