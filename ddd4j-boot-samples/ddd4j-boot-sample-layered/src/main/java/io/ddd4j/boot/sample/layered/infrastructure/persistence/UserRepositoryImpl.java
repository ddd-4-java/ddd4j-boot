package io.ddd4j.boot.sample.layered.infrastructure.persistence;

import io.ddd4j.boot.sample.layered.domain.model.User;
import io.ddd4j.boot.sample.layered.domain.model.UserQuery;
import io.ddd4j.boot.sample.layered.domain.model.UserRepository;
import io.ddd4j.data.mybatisplus.repository.impl.BaseRepositoryImpl;
import io.ddd4j.spring.annotation.DomainRepository;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * 用户的 MyBatis-Plus 仓储。绑定 Mapper 后，基类为用户聚合和查询对象注册同一仓储。
 * 用户表的字符串主键对应 {@link User#id()}，普通增删改查沿用基类映射。
 *
 * @author wandl
 */
@DomainRepository
public class UserRepositoryImpl extends BaseRepositoryImpl<UserMapper, User, UserPO, UserQuery, String>
        implements UserRepository {

    /**
     * 供手动装配使用。首次读写前需要调用 {@code setBaseMapper(mapper)}。
     */
    public UserRepositoryImpl() {
    }

    /**
     * 使用 Spring 为当前数据源创建的 Mapper。
     *
     * @param mapper 用户表映射器
     */
    @Autowired
    public UserRepositoryImpl(UserMapper mapper) {
        super(mapper);
    }
}
