package io.ddd4j.boot.sample.infrastructure.order.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单项实体（持久化层）
 */
@TableName("t_order_item")
public class OrderItemEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String productId;
    private String productName;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal totalPrice;
    private String currency;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 创建订单明细持久化对象。 */
    public OrderItemEntity() {
    }

    /** {@return 实体标识} */
    public Long getId() {
        return this.id;
    }

    /**
     * 设置实体标识。
     * @param id 实体标识
     */
    public void setId(final Long id) {
        this.id = id;
    }

    /** {@return 订单标识} */
    public Long getOrderId() {
        return this.orderId;
    }

    /**
     * 设置订单标识。
     * @param orderId 订单标识
     */
    public void setOrderId(final Long orderId) {
        this.orderId = orderId;
    }

    /** {@return 商品标识} */
    public String getProductId() {
        return this.productId;
    }

    /**
     * 设置商品标识。
     * @param productId 商品标识
     */
    public void setProductId(final String productId) {
        this.productId = productId;
    }

    /** {@return 商品名称} */
    public String getProductName() {
        return this.productName;
    }

    /**
     * 设置商品名称。
     * @param productName 商品名称
     */
    public void setProductName(final String productName) {
        this.productName = productName;
    }

    /** {@return 购买数量} */
    public Integer getQuantity() {
        return this.quantity;
    }

    /**
     * 设置购买数量。
     * @param quantity 购买数量
     */
    public void setQuantity(final Integer quantity) {
        this.quantity = quantity;
    }

    /** {@return 商品单价} */
    public BigDecimal getUnitPrice() {
        return this.unitPrice;
    }

    /**
     * 设置商品单价。
     * @param unitPrice 商品单价
     */
    public void setUnitPrice(final BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    /** {@return 明细总价} */
    public BigDecimal getTotalPrice() {
        return this.totalPrice;
    }

    /**
     * 设置明细总价。
     * @param totalPrice 明细总价
     */
    public void setTotalPrice(final BigDecimal totalPrice) {
        this.totalPrice = totalPrice;
    }

    /** {@return 币种} */
    public String getCurrency() {
        return this.currency;
    }

    /**
     * 设置币种。
     * @param currency 币种
     */
    public void setCurrency(final String currency) {
        this.currency = currency;
    }

    /** {@return 创建时间} */
    public LocalDateTime getCreateTime() {
        return this.createTime;
    }

    /**
     * 设置创建时间。
     * @param createTime 创建时间
     */
    public void setCreateTime(final LocalDateTime createTime) {
        this.createTime = createTime;
    }

    /** {@return 更新时间} */
    public LocalDateTime getUpdateTime() {
        return this.updateTime;
    }

    /**
     * 设置更新时间。
     * @param updateTime 更新时间
     */
    public void setUpdateTime(final LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}