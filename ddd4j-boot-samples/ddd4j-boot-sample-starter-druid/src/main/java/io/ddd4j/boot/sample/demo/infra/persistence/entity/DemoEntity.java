package io.ddd4j.boot.sample.demo.infra.persistence.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.ddd4j.core.ddd.model.Entity;

/**
 * Demo实体（持久化层）
 */
@TableName("t_demo")
public class DemoEntity implements Entity<Long> {

    @Override
    public Long id() {
        return id;
    }

    /** 实体标识。 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 名称。 */
    @TableField("name")
    private String name;

    /** 简介。 */
    @TableField("intro")
    private String intro;

    /** 排序条件。 */
    @TableField("order_by")
    private Integer orderBy;

    /** 状态。 */
    @TableField("`status`")
    private Integer status;

    /** 创建时间。 */
    @TableField("create_time")
    private java.time.LocalDateTime createTime;

    /** 更新时间。 */
    @TableField("update_time")
    private java.time.LocalDateTime updateTime;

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

    /** {@return 名称} */
    public String getName() {
        return name;
    }

    /**
     * 设置名称。
     * @param name 名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /** {@return 简介} */
    public String getIntro() {
        return intro;
    }

    /**
     * 设置简介。
     * @param intro 简介
     */
    public void setIntro(String intro) {
        this.intro = intro;
    }

    /** {@return 排序条件} */
    public Integer getOrderBy() {
        return orderBy;
    }

    /**
     * 设置排序条件。
     * @param orderBy 排序条件
     */
    public void setOrderBy(Integer orderBy) {
        this.orderBy = orderBy;
    }

    /** {@return 状态} */
    public Integer getStatus() {
        return status;
    }

    /**
     * 设置状态。
     * @param status 状态
     */
    public void setStatus(Integer status) {
        this.status = status;
    }

    /** {@return 创建时间} */
    public java.time.LocalDateTime getCreateTime() {
        return createTime;
    }

    /**
     * 设置创建时间。
     * @param createTime 创建时间
     */
    public void setCreateTime(java.time.LocalDateTime createTime) {
        this.createTime = createTime;
    }

    /** {@return 更新时间} */
    public java.time.LocalDateTime getUpdateTime() {
        return updateTime;
    }

    /**
     * 设置更新时间。
     * @param updateTime 更新时间
     */
    public void setUpdateTime(java.time.LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }
}
