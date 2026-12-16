package io.ddd4j.boot.sample.layered.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 用户持久化对象（PO）。
 *
 * <p>与领域模型 {@link io.ddd4j.boot.sample.layered.domain.model.User} 分离，
 * 带 MyBatis Plus 注解（{@code @TableName/@TableId/@TableLogic/@TableField}）。
 * {@code BaseRepositoryImpl} 通过 BeanKit 双向拷贝自动完成 Model↔PO 转换。
 *
 * @author wandl
 */
@TableName("sample_user")
public class UserPO {

    @TableId
    private String id;

    @TableField("phone")
    private String phone;

    private String nickname;

    private Integer status;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

    /**
     * 读取用户标识。
     *
     * @return 用户标识
     */
    public String getId() {
        return id;
    }

    /**
     * 设置用户标识。
     *
     * @param id 用户标识
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 读取用户手机号。
     *
     * @return 用户手机号
     */
    public String getPhone() {
        return phone;
    }

    /**
     * 设置用户手机号。
     *
     * @param phone 用户手机号
     */
    public void setPhone(String phone) {
        this.phone = phone;
    }

    /**
     * 读取用户昵称。
     *
     * @return 用户昵称
     */
    public String getNickname() {
        return nickname;
    }

    /**
     * 设置用户昵称。
     *
     * @param nickname 用户昵称
     */
    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    /**
     * 读取启用状态，1 表示启用，0 表示禁用。
     *
     * @return 启用状态，1 表示启用，0 表示禁用
     */
    public Integer getStatus() {
        return status;
    }

    /**
     * 设置启用状态，1 表示启用，0 表示禁用。
     *
     * @param status 启用状态，1 表示启用，0 表示禁用
     */
    public void setStatus(Integer status) {
        this.status = status;
    }

    /**
     * 读取创建时间。
     *
     * @return 创建时间
     */
    public LocalDateTime getCreateTime() {
        return createTime;
    }

    /**
     * 设置创建时间。
     *
     * @param createTime 创建时间
     */
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    /**
     * 读取最近更新时间。
     *
     * @return 最近更新时间
     */
    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    /**
     * 设置最近更新时间。
     *
     * @param updateTime 最近更新时间
     */
    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    /**
     * 读取逻辑删除标记，1 表示已删除。
     *
     * @return 逻辑删除标记，1 表示已删除
     */
    public Integer getDelFlag() {
        return delFlag;
    }

    /**
     * 设置逻辑删除标记，1 表示已删除。
     *
     * @param delFlag 逻辑删除标记，1 表示已删除
     */
    public void setDelFlag(Integer delFlag) {
        this.delFlag = delFlag;
    }
}