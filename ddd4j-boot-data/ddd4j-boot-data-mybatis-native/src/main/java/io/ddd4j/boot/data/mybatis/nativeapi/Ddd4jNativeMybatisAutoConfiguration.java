package io.ddd4j.boot.data.mybatis.nativeapi;

import io.ddd4j.data.mybatis.config.Ddd4jMybatisConfigurer;
import org.apache.ibatis.enhance.plugins.MybatisEnhanceInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;

import javax.sql.DataSource;

/**
 * 原生 MyBatis Starter 会把此插件加入 SqlSessionFactory。
 * 检测到 MyBatis-Plus 时退出，避免两套增强链重复改写 SQL。
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigureAfter(DataSourceAutoConfiguration.class)
@AutoConfigureBefore(name = "org.mybatis.spring.boot.autoconfigure.MybatisAutoConfiguration")
@ConditionalOnClass({MybatisEnhanceInterceptor.class, Ddd4jMybatisConfigurer.class})
@ConditionalOnMissingClass("com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor")
@ConditionalOnBean(DataSource.class)
@ConditionalOnProperty(prefix = "ddd4j.data.mybatis", name = "enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jNativeMybatisAutoConfiguration {

    /**
     * 选择用户配置器或使用底座默认策略。
     *
     * @param configurer 原生 MyBatis 可选配置器
     * @return 原生 SQL 增强拦截器
     */
    @Bean
    @ConditionalOnMissingBean
    public MybatisEnhanceInterceptor mybatisEnhanceInterceptor(ObjectProvider<Ddd4jMybatisConfigurer> configurer) {
        return configurer.getIfAvailable(Ddd4jMybatisConfigurer::new).build();
    }
}
