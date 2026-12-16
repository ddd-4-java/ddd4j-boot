package io.ddd4j.boot.sample.demo.app.dto;

import io.swagger.v3.oas.annotations.media.Schema;


import java.time.LocalDateTime;

/**
 * Demo数据传输对象
 */
@Schema(description = "Demo信息")

public class DemoDTO {

    @Schema(description = "ID", example = "1")
    private Long id;

    @Schema(description = "名称", example = "示例名称")
    private String name;

    @Schema(description = "描述", example = "这是一个示例描述")
    private String intro;

    @Schema(description = "显示顺序", example = "1")
    private Integer orderBy;

    @Schema(description = "状态（0:禁用|1:可用）", example = "1")
    private Integer status;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;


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
}

