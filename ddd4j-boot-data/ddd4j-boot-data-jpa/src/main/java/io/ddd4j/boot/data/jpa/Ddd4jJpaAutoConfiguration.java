package io.ddd4j.boot.data.jpa;

import io.ddd4j.data.jpa.repository.impl.BaseRepositoryImpl;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;

/** 为可唯一解析的持久化单元提供事务级仓储装配。 */
@AutoConfiguration(afterName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass({BaseRepositoryImpl.class, EntityManagerFactoryUtils.class, EntityManagerFactory.class})
@ConditionalOnSingleCandidate(EntityManagerFactory.class)
@ConditionalOnProperty(prefix = "ddd4j.data.jpa", name = "enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jJpaAutoConfiguration {

    /**
     * 供 Spring 在装配条件成立时创建 JPA 仓储配置。
     */
    public Ddd4jJpaAutoConfiguration() {
    }

    /**
     * 提供受 Spring 事务约束的仓储作用域。
     *
     * @param factory 当前持久化单元的实体管理器工厂
     * @return 事务内可使用的仓储作用域
     */
    @Bean
    @ConditionalOnMissingBean
    public JpaRepositoryScope jpaRepositoryScope(EntityManagerFactory factory) {
        return new JpaRepositoryScope(factory);
    }
}
