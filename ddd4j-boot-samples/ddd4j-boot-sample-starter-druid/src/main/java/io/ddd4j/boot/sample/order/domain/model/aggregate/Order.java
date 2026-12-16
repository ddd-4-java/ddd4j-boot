package io.ddd4j.boot.sample.order.domain.model.aggregate;

import io.ddd4j.boot.sample.order.domain.event.*;
import io.ddd4j.boot.sample.order.domain.model.entity.OrderItem;
import io.ddd4j.boot.sample.order.domain.model.vo.Address;
import io.ddd4j.boot.sample.order.domain.model.vo.Money;
import io.ddd4j.boot.sample.order.domain.model.vo.OrderStatus;
import io.ddd4j.core.ddd.model.Entity;


import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 订单聚合根
 */


public class Order implements Entity<Long> {

    @Override
    public Long id() {
        return id;
    }

    /** 实体标识。 */
    private Long id;
    /** 订单号。 */
    private String orderNo;
    /** 用户标识。 */
    private Long userId;
    /** 状态。 */
    private OrderStatus status;
    /** 订单总金额。 */
    private Money totalAmount;
    /** 收货地址。 */
    private Address shippingAddress;
    /** 订单备注。 */
    private String remark;
    /** 支付时间。 */
    private LocalDateTime paidTime;
    /** 发货时间。 */
    private LocalDateTime shippedTime;
    /** 签收时间。 */
    private LocalDateTime deliveredTime;
    /** 创建时间。 */
    private LocalDateTime createTime;
    /** 更新时间。 */
    private LocalDateTime updateTime;

    /** 订单明细集合。 */
    private List<OrderItem> items = new ArrayList<>();

    // 领域事件列表（不持久化）
    private transient List<DomainEvent> domainEvents = new ArrayList<>();

    /**
     * 创建订单
     *
     * @param orderNo 订单号
     * @param userId 用户标识
     * @param shippingAddress 收货地址
     * @param items 订单明细集合
     * @return 按初始状态创建的订单
     */
    public static Order create(String orderNo, Long userId, Address shippingAddress, List<OrderItem> items) {
        if (orderNo == null || orderNo.trim().isEmpty()) {
            throw new IllegalArgumentException("订单号不能为空");
        }
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("订单项不能为空");
        }

        Order order = new Order();
        order.orderNo = orderNo;
        order.userId = userId;
        order.status = OrderStatus.PENDING;
        order.shippingAddress = shippingAddress;
        order.items = new ArrayList<>(items);
        order.calculateTotalAmount();

        // 发布订单创建事件
        order.addDomainEvent(new OrderCreatedEvent(null, orderNo, userId, order.totalAmount.toString()));

        return order;
    }

    /**
     * 添加领域事件
     *
     * @param event 事件
     */
    public void addDomainEvent(DomainEvent event) {
        if (domainEvents == null) {
            domainEvents = new ArrayList<>();
        }
        domainEvents.add(event);
    }

    /**
     * 获取所有领域事件
     *
     * @return 待发布的领域事件
     */
    public List<DomainEvent> getDomainEvents() {
        return domainEvents != null ? Collections.unmodifiableList(domainEvents) : Collections.emptyList();
    }

    /**
     * 清空领域事件
     */
    public void clearDomainEvents() {
        if (domainEvents != null) {
            domainEvents.clear();
        }
    }

    /**
     * 计算订单总金额
     */
    public void calculateTotalAmount() {
        if (items == null || items.isEmpty()) {
            this.totalAmount = new Money(BigDecimal.ZERO, "CNY");
            return;
        }

        Money total = items.stream()
                .map(OrderItem::calculateTotal)
                .reduce(new Money(BigDecimal.ZERO, "CNY"), Money::add);

        this.totalAmount = total;
    }

    /**
     * 添加订单项
     *
     * @param item 订单明细
     */
    public void addItem(OrderItem item) {
        if (item == null) {
            throw new IllegalArgumentException("订单项不能为空");
        }
        if (this.status != OrderStatus.PENDING) {
            throw new IllegalStateException("只有待支付状态的订单才能添加订单项");
        }
        this.items.add(item);
        calculateTotalAmount();
    }

    /**
     * 移除订单项
     *
     * @param itemId 明细标识
     */
    public void removeItem(Long itemId) {
        if (this.status != OrderStatus.PENDING) {
            throw new IllegalStateException("只有待支付状态的订单才能移除订单项");
        }
        this.items.removeIf(item -> item.getId() != null && item.getId().equals(itemId));
        calculateTotalAmount();
    }

    /**
     * 支付订单
     *
     * @param paymentMethod 支付方式
     */
    public void pay(String paymentMethod) {
        if (this.status != OrderStatus.PENDING) {
            throw new IllegalStateException("只有待支付状态的订单才能支付");
        }
        this.status = OrderStatus.PAID;
        this.paidTime = LocalDateTime.now();

        // 发布订单支付事件
        addDomainEvent(new OrderPaidEvent(this.id, this.orderNo, this.userId, paymentMethod));
    }

    /**
     * 取消订单
     *
     * @param reason 取消原因
     */
    public void cancel(String reason) {
        if (this.status == OrderStatus.COMPLETED || this.status == OrderStatus.CANCELLED) {
            throw new IllegalStateException("已完成或已取消的订单不能再次取消");
        }
        if (this.status == OrderStatus.SHIPPED || this.status == OrderStatus.DELIVERED) {
            throw new IllegalStateException("已发货的订单不能取消");
        }
        this.status = OrderStatus.CANCELLED;

        // 发布订单取消事件
        addDomainEvent(new OrderCancelledEvent(this.id, this.orderNo, this.userId, reason));
    }

    /**
     * 发货
     *
     * @param trackingNumber 物流单号
     * @param logisticsCompany 物流公司
     */
    public void ship(String trackingNumber, String logisticsCompany) {
        if (this.status != OrderStatus.PAID) {
            throw new IllegalStateException("只有已支付状态的订单才能发货");
        }
        this.status = OrderStatus.SHIPPED;
        this.shippedTime = LocalDateTime.now();

        // 发布订单发货事件
        addDomainEvent(new OrderShippedEvent(this.id, this.orderNo, this.userId, trackingNumber, logisticsCompany));
    }

    /**
     * 确认收货
     */
    public void confirmDelivery() {
        if (this.status != OrderStatus.SHIPPED) {
            throw new IllegalStateException("只有已发货状态的订单才能确认收货");
        }
        this.status = OrderStatus.DELIVERED;
        this.deliveredTime = LocalDateTime.now();
    }

    /**
     * 完成订单
     */
    public void complete() {
        if (this.status != OrderStatus.DELIVERED) {
            throw new IllegalStateException("只有已送达状态的订单才能完成");
        }
        this.status = OrderStatus.COMPLETED;
    }

    /**
     * 更新收货地址
     *
     * @param newAddress 变更后的收货地址
     */
    public void updateShippingAddress(Address newAddress) {
        if (this.status != OrderStatus.PENDING) {
            throw new IllegalStateException("只有待支付状态的订单才能修改收货地址");
        }
        this.shippingAddress = newAddress;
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

    /** {@return 订单总金额} */
    public Money getTotalAmount() {
        return totalAmount;
    }

    /**
     * 设置订单总金额。
     * @param totalAmount 订单总金额
     */
    public void setTotalAmount(Money totalAmount) {
        this.totalAmount = totalAmount;
    }

    /** {@return 收货地址} */
    public Address getShippingAddress() {
        return shippingAddress;
    }

    /**
     * 设置收货地址。
     * @param shippingAddress 收货地址
     */
    public void setShippingAddress(Address shippingAddress) {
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
    public LocalDateTime getCreateTime() {
        return createTime;
    }

    /**
     * 设置创建时间。
     * @param createTime 创建时间
     */
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    /** {@return 更新时间} */
    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    /**
     * 设置更新时间。
     * @param updateTime 更新时间
     */
    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    /** {@return 订单明细集合} */
    public List<OrderItem> getItems() {
        return items;
    }

    /**
     * 设置订单明细集合。
     * @param items 订单明细集合
     */
    public void setItems(List<OrderItem> items) {
        this.items = items;
    }
}

