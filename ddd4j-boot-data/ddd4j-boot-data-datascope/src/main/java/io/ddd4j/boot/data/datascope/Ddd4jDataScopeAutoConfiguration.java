package io.ddd4j.boot.data.datascope;

import io.github.easy4j.validation.constraintvalidators.RequiresDataPermissionsValidator;
import io.github.easy4j.validation.provider.DataScopeProvider;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Scope;

/**
 * 保留数据权限模块坐标和直接注入校验器的入口。注解校验仍由 Boot 原生校验工厂按约束实例注入策略。
 * 应用必须提供可唯一解析的策略，缺失或歧义时由 Spring 在首次校验时报错。
 */
@AutoConfiguration(afterName = "io.ddd4j.boot.auth.satoken.SaTokenEnhanceAutoConfiguration")
@ConditionalOnClass(RequiresDataPermissionsValidator.class)
@ConditionalOnProperty(prefix = "ddd4j.datascope", name = "enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jDataScopeAutoConfiguration {

    /**
     * 供 Spring 在装配条件成立时创建数据权限校验配置。
     */
    public Ddd4jDataScopeAutoConfiguration() {
    }

    /**
     * 校验器会保存注解的 dataType，不能在不同约束之间共享。
     *
     * @param provider 当前应用的数据权限提供者
     * @return Easy4J 数据权限校验器
     */
    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    @ConditionalOnSingleCandidate(DataScopeProvider.class)
    @ConditionalOnMissingBean
    public RequiresDataPermissionsValidator requiresDataPermissionsValidator(DataScopeProvider provider) {
        return new RequiresDataPermissionsValidator(provider);
    }
}
