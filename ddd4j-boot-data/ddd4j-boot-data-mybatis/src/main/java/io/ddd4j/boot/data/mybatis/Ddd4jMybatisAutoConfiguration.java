package io.ddd4j.boot.data.mybatis;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import io.ddd4j.data.mybatis.config.Ddd4jMybatisConfigurer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * 复用 DDD4J 中立装配器创建增强组件执行链。
 * 应用可提供 Ddd4jMybatisConfigurer 配置租户、权限、加密和签名；已有插件 Bean 优先。
 */
@AutoConfiguration
@Configuration(proxyBeanMethods = false)
@ConditionalOnBean(DataSource.class)
@AutoConfigureAfter({DataSourceAutoConfiguration.class})
public class Ddd4jMybatisAutoConfiguration {

    /**
     * 生成增强链；用户定义的外层插件优先。
     *
     * @param configurers 应用提供的增强链配置，无配置时使用默认装配器
     * @return 装配完成的 MyBatis-Plus 增强拦截器
     */
    @Bean
    @ConditionalOnMissingBean(MybatisPlusInterceptor.class)
    public MybatisPlusInterceptor mybatisPlusInterceptor(ObjectProvider<Ddd4jMybatisConfigurer> configurers) {
        return configurers.getIfAvailable(Ddd4jMybatisConfigurer::new).build();
    }
}
