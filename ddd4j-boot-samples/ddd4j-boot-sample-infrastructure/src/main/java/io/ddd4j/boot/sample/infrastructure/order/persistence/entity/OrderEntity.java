package io.ddd4j.boot.sample.infrastructure.order.persistence.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体（持久化层）
 */
@TableName("t_order")
public class OrderEntity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private String status;
    private BigDecimal totalAmount;
    private String currency;
    private String province;
    private String city;
    private String district;
    private String detail;
    private String zipCode;
    private String remark;
    private LocalDateTime paidTime;
    private LocalDateTime shippedTime;
    private LocalDateTime deliveredTime;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 创建订单持久化对象。 */
    public OrderEntity() {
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

    /** {@return 订单号} */
    public String getOrderNo() {
        return this.orderNo;
    }

    /**
     * 设置订单号。
     * @param orderNo 订单号
     */
    public void setOrderNo(final String orderNo) {
        this.orderNo = orderNo;
    }

    /** {@return 用户标识} */
    public Long getUserId() {
        return this.userId;
    }

    /**
     * 设置用户标识。
     * @param userId 用户标识
     */
    public void setUserId(final Long userId) {
        this.userId = userId;
    }

    /** {@return 状态} */
    public String getStatus() {
        return this.status;
    }

    /**
     * 设置状态。
     * @param status 状态
     */
    public void setStatus(final String status) {
        this.status = status;
    }

    /** {@return 订单总金额} */
    public BigDecimal getTotalAmount() {
        return this.totalAmount;
    }

    /**
     * 设置订单总金额。
     * @param totalAmount 订单总金额
     */
    public void setTotalAmount(final BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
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

    /** {@return 省份} */
    public String getProvince() {
        return this.province;
    }

    /**
     * 设置省份。
     * @param province 省份
     */
    public void setProvince(final String province) {
        this.province = province;
    }

    /** {@return 城市} */
    public String getCity() {
        return this.city;
    }

    /**
     * 设置城市。
     * @param city 城市
     */
    public void setCity(final String city) {
        this.city = city;
    }

    /** {@return 区县} */
    public String getDistrict() {
        return this.district;
    }

    /**
     * 设置区县。
     * @param district 区县
     */
    public void setDistrict(final String district) {
        this.district = district;
    }

    /** {@return 详细地址} */
    public String getDetail() {
        return this.detail;
    }

    /**
     * 设置详细地址。
     * @param detail 详细地址
     */
    public void setDetail(final String detail) {
        this.detail = detail;
    }

    /** {@return 邮政编码} */
    public String getZipCode() {
        return this.zipCode;
    }

    /**
     * 设置邮政编码。
     * @param zipCode 邮政编码
     */
    public void setZipCode(final String zipCode) {
        this.zipCode = zipCode;
    }

    /** {@return 订单备注} */
    public String getRemark() {
        return this.remark;
    }

    /**
     * 设置订单备注。
     * @param remark 订单备注
     */
    public void setRemark(final String remark) {
        this.remark = remark;
    }

    /** {@return 支付时间} */
    public LocalDateTime getPaidTime() {
        return this.paidTime;
    }

    /**
     * 设置支付时间。
     * @param paidTime 支付时间
     */
    public void setPaidTime(final LocalDateTime paidTime) {
        this.paidTime = paidTime;
    }

    /** {@return 发货时间} */
    public LocalDateTime getShippedTime() {
        return this.shippedTime;
    }

    /**
     * 设置发货时间。
     * @param shippedTime 发货时间
     */
    public void setShippedTime(final LocalDateTime shippedTime) {
        this.shippedTime = shippedTime;
    }

    /** {@return 签收时间} */
    public LocalDateTime getDeliveredTime() {
        return this.deliveredTime;
    }

    /**
     * 设置签收时间。
     * @param deliveredTime 签收时间
     */
    public void setDeliveredTime(final LocalDateTime deliveredTime) {
        this.deliveredTime = deliveredTime;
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