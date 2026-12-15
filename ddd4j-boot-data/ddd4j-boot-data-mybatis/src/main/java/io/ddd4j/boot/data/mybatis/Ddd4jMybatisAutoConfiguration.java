package io.ddd4j.boot.data.mybatis;

import com.baomidou.mybatisplus.enhance.plugins.MybatisPlusEnhanceInterceptor;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import io.ddd4j.data.mybatisplus.config.Ddd4jMybatisConfigurer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.context.annotation.Bean;

import javax.sql.DataSource;

/**
 * 沿用原坐标装配 DDD4J 的 MyBatis-Plus 增强链。
 * 默认保留分页、乐观锁及全表更新保护。应用可提供配置器启用租户等策略，或接管整条链。
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigureAfter(DataSourceAutoConfiguration.class)
@AutoConfigureBefore(name = "com.baomidou.mybatisplus.autoconfigure.MybatisPlusAutoConfiguration")
@ConditionalOnClass({MybatisPlusEnhanceInterceptor.class, Ddd4jMybatisConfigurer.class})
@ConditionalOnBean(DataSource.class)
@ConditionalOnProperty(prefix = "ddd4j.data.mybatisplus", name = "enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jMybatisAutoConfiguration {

    private final Ddd4jMybatisConfigurer configurer;

    /** 保留直接构造配置并调用无参工厂的原有入口。 */
    public Ddd4jMybatisAutoConfiguration() {
        this(new Ddd4jMybatisConfigurer());
    }

    /**
     * 使用宿主提供的增强配置。
     *
     * @param configurer MyBatis-Plus 增强配置器
     */
    @Autowired(required = false)
    public Ddd4jMybatisAutoConfiguration(Ddd4jMybatisConfigurer configurer) {
        this.configurer = configurer;
    }

    /**
     * 按宿主配置创建 MyBatis-Plus 拦截器链。
     *
     * @return 上游配置器构建的增强链
     */
    @Bean
    @ConditionalOnMissingBean(MybatisPlusInterceptor.class)
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        return configurer.build();
    }
}
