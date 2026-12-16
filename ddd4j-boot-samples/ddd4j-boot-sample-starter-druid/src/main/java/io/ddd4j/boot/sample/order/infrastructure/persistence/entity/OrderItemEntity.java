package io.ddd4j.boot.sample.order.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.ddd4j.core.ddd.model.Entity;


import java.math.BigDecimal;

/**
 * 订单项实体（持久化层）
 */


@TableName("t_order_item")
public class OrderItemEntity implements Entity<Long> {

    @Override
    public Long id() {
        return id;
    }

    /** 实体标识。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单标识。 */
    private Long orderId;

    /** 商品标识。 */
    private String productId;

    /** 商品名称。 */
    private String productName;

    /** 购买数量。 */
    private Integer quantity;

    /** 商品单价。 */
    private BigDecimal unitPrice;

    /** 明细总价。 */
    private BigDecimal totalPrice;

    /** 币种。 */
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

    /** {@return 订单标识} */
    public Long getOrderId() {
        return orderId;
    }

    /**
     * 设置订单标识。
     * @param orderId 订单标识
     */
    public void setOrderId(Long orderId) {
        this.orderId = orderId;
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

    /** {@return 明细总价} */
    public BigDecimal getTotalPrice() {
        return totalPrice;
    }

    /**
     * 设置明细总价。
     * @param totalPrice 明细总价
     */
    public void setTotalPrice(BigDecimal totalPrice) {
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
