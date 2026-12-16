package io.ddd4j.boot.sample.order.infrastructure.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.ddd4j.core.ddd.model.Entity;


import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单实体（持久化层）
 */


@TableName("t_order")
public class OrderEntity implements Entity<Long> {

    @Override
    public Long id() {
        return id;
    }

    /** 实体标识。 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 订单号。 */
    private String orderNo;

    /** 用户标识。 */
    private Long userId;

    /** 状态。 */
    private String status;

    /** 订单总金额。 */
    private BigDecimal totalAmount;

    /** 币种。 */
    private String currency;

    /** 省份。 */
    private String province;

    /** 城市。 */
    private String city;

    /** 区县。 */
    private String district;

    /** 详细地址。 */
    private String detail;

    /** 邮政编码。 */
    private String zipCode;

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
    public String getStatus() {
        return status;
    }

    /**
     * 设置状态。
     * @param status 状态
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /** {@return 订单总金额} */
    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    /**
     * 设置订单总金额。
     * @param totalAmount 订单总金额
     */
    public void setTotalAmount(BigDecimal totalAmount) {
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
}
