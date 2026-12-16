package io.ddd4j.boot.sample.layered.domain.model;

import io.ddd4j.core.ddd.model.AggregateRoot;
import io.ddd4j.spring.annotation.DomainEntity;
import org.springframework.util.StringUtils;

import java.util.Objects;

/**
 * 用户聚合根（充血模型）。
 *
 * <p>继承 {@link AggregateRoot} 即获得框架无关的充血持久化能力：
 * <pre>
 * user.save();        // 新增
 * user.update();      // 更新
 * User.delete(query); // 条件删除
 * </pre>
 *
 * <p>领域行为直接写在聚合根上（充血），而非 Service 层（贫血）。
 *
 * @author wandl
 */
@DomainEntity(aggregateRoot = true)
public class User extends AggregateRoot<String> {

    /**
     * 用户ID
     */
    private String id;

    /**
     * 手机号（业务键）
     */
    private String phone;

    /**
     * 昵称
     */
    private String nickname;

    /**
     * 状态：0-禁用，1-启用
     */
    private Integer status;

    /**
     * 供持久化映射重建用户，保留数据库记录中的状态。
     */
    protected User() {
    }

    /**
     * 注册新用户（领域行为）。
     *
     * @param phone    手机号
     * @param nickname 昵称
     */
    public User(String phone, String nickname) {
        this.phone = phone;
        this.nickname = nickname;
        this.status = 1;
    }

    @Override
    public String id() {
        return id;
    }

    /**
     * 修改昵称（领域行为）。
     *
     * @param nickname 新昵称
     * @return 更新昵称后的用户
     */
    public User rename(String nickname) {
        if (!StringUtils.hasText(nickname)) {
            throw new IllegalArgumentException("昵称不能为空");
        }
        this.nickname = nickname;
        return this;
    }

    /**
     * 禁用用户（领域行为）。
     *
     * @return 禁用后的用户
     */
    public User disable() {
        this.status = 0;
        return this;
    }

    /**
     * 启用用户（领域行为）。
     *
     * @return 启用后的用户
     */
    public User enable() {
        this.status = 1;
        return this;
    }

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

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User)) return false;
        User user = (User) o;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

}