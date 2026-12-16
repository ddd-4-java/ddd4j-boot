package io.ddd4j.boot.sample.domain.order.model.entity;

import io.ddd4j.boot.sample.domain.order.model.vo.Money;
import io.ddd4j.core.ddd.model.Entity;

import java.math.BigDecimal;

/**
 * 订单项实体。
 *
 * <p>ddd4j 2.0.x 中实体基类已收敛为 {@link Entity} 接口，不存在
 * 旧的 {@code io.ddd4j.core.entity.BaseEntity}。本类显式实现该接口并提供
 * 显式 getter/setter，避免依赖未启用的 Lombok 注解处理器。</p>
 */
public class OrderItem implements Entity<Long> {

    /** 记录标识。 */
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
    private Money unitPrice;
    /** 明细小计。 */
    private Money totalPrice;

    /**
     * 创建订单明细。
     */
    public OrderItem() {
    }

    /**
     * 创建订单明细。
     *
     * @param productId 商品标识
     * @param productName 商品名称
     * @param quantity 购买数量
     * @param unitPrice 商品单价
     */
    public OrderItem(String productId, String productName, Integer quantity, Money unitPrice) {
        if (productId == null || productId.trim().isEmpty()) {
            throw new IllegalArgumentException("商品ID不能为空");
        }
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("商品数量必须大于0");
        }
        if (unitPrice == null) {
            throw new IllegalArgumentException("单价不能为空");
        }
        this.productId = productId;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    @Override
    public Long id() {
        return id;
    }

    /** @return 订单明细标识 */
    public Long getId() {
        return id;
    }

    /**
     * 设置订单明细标识。
     *
     * @param id 订单明细标识
     */
    public void setId(Long id) {
        this.id = id;
    }

    /** @return 订单标识 */
    public Long getOrderId() {
        return orderId;
    }

    /**
     * 设置订单标识。
     *
     * @param orderId 订单标识
     */
    public void setOrderId(Long orderId) {
        this.orderId = orderId;
    }

    /** @return 商品标识 */
    public String getProductId() {
        return productId;
    }

    /**
     * 设置商品标识。
     *
     * @param productId 商品标识
     */
    public void setProductId(String productId) {
        this.productId = productId;
    }

    /** @return 商品名称 */
    public String getProductName() {
        return productName;
    }

    /**
     * 设置商品名称。
     *
     * @param productName 商品名称
     */
    public void setProductName(String productName) {
        this.productName = productName;
    }

    /** @return 购买数量 */
    public Integer getQuantity() {
        return quantity;
    }

    /**
     * 设置购买数量。
     *
     * @param quantity 购买数量
     */
    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    /** @return 商品单价 */
    public Money getUnitPrice() {
        return unitPrice;
    }

    /**
     * 设置商品单价。
     *
     * @param unitPrice 商品单价
     */
    public void setUnitPrice(Money unitPrice) {
        this.unitPrice = unitPrice;
    }

    /** @return 明细小计 */
    public Money getTotalPrice() {
        return totalPrice;
    }

    /**
     * 设置明细小计。
     *
     * @param totalPrice 明细小计
     */
    public void setTotalPrice(Money totalPrice) {
        this.totalPrice = totalPrice;
    }

    /**
     * 更新商品数量并重新计算明细小计。
     *
     * @param newQuantity 修改后的购买数量
     */
    public void updateQuantity(Integer newQuantity) {
        if (newQuantity == null || newQuantity <= 0) {
            throw new IllegalArgumentException("商品数量必须大于0");
        }
        this.quantity = newQuantity;
        this.totalPrice = unitPrice.multiply(BigDecimal.valueOf(newQuantity));
    }

    /**
     * 按购买数量计算明细金额。
     *
     * @return 单价与购买数量的乘积
     */
    public Money calculateTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }
}
