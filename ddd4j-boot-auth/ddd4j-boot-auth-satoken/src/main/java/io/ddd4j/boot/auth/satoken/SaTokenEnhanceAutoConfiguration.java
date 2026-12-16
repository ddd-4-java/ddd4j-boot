package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import io.ddd4j.auth.satoken.config.SaTokenRuntimeRegistration;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import io.ddd4j.auth.satoken.handler.SaInternalCheckHandler;
import io.ddd4j.auth.satoken.handler.SaMixCheckLoginHandler;
import io.ddd4j.auth.satoken.subject.SaTokenDataSubjectProvider;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectDataBridge;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectProvider;
import io.ddd4j.auth.spring.satoken.SaTokenExceptionHandler;
import io.ddd4j.core.subject.SubjectProvider;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;
import org.springframework.web.servlet.handler.MappedInterceptor;

/**
 * Sa-Token 注解、主体及会话装配。核心主体生命周期统一由 Boot Core 的 SpringContextBridge 管理。
 * 仅在应用显式启用安全属性并且未提供 StpLogic 时接管登录模式。
 */
@AutoConfiguration
@ConditionalOnClass(name = "cn.dev33.satoken.stp.StpUtil")
@ConditionalOnProperty(prefix = "ddd4j.auth", name = "provider", havingValue = "satoken", matchIfMissing = true)
public class SaTokenEnhanceAutoConfiguration {

    /**
     * 创建 Sa-Token 自动配置，供 Spring 按应用设置装配登录与会话组件。
     */
    public SaTokenEnhanceAutoConfiguration() {
    }

    private static final String PREFIX = "ddd4j.auth.satoken";

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = PREFIX, name = "enabled", havingValue = "true", matchIfMissing = true)
    @Import(SaTokenDataContextConfiguration.class)
    static class SubjectConfiguration {

        @Bean
        @ConditionalOnMissingBean(name = "ddd4jSaTokenAnnotationHandlerRegistrar")
        InitializingBean ddd4jSaTokenAnnotationHandlerRegistrar(
                SaMixCheckLoginHandler mixed, SaInternalCheckHandler internal) {
            return () -> {
                SaAnnotationStrategy.instance.getAnnotation = AnnotatedElementUtils::getMergedAnnotation;
                SaAnnotationStrategy.instance.registerAnnotationHandler(mixed);
                SaAnnotationStrategy.instance.registerAnnotationHandler(internal);
            };
        }

        @Bean
        @ConditionalOnMissingBean
        SaMixCheckLoginHandler saMixCheckLoginHandler() {
            return new SaMixCheckLoginHandler();
        }

        @Bean
        @ConditionalOnMissingBean
        SaInternalCheckHandler saInternalCheckHandler() {
            return new SaInternalCheckHandler();
        }

        @Bean
        @ConditionalOnMissingBean(SubjectProvider.class)
        SubjectProvider saTokenSubjectProvider(Environment environment) {
            return environment.getProperty(PREFIX + ".data-context-enabled", Boolean.class, false)
                    ? new SaTokenDataSubjectProvider() : new SaTokenSubjectProvider();
        }

        @Bean
        @ConditionalOnMissingBean(StpInterface.class)
        SaTokenSubjectDataBridge saTokenSubjectDataBridge() {
            return new SaTokenSubjectDataBridge();
        }

        @Configuration(proxyBeanMethods = false)
        @ConditionalOnProperty(prefix = PREFIX, name = "enabled", havingValue = "true")
        @ConditionalOnMissingBean({StpLogic.class, SaTokenRuntimeRegistration.class})
        @EnableConfigurationProperties
        static class SecurityConfiguration {

            @Bean
            @ConditionalOnMissingBean
            @ConfigurationProperties(PREFIX)
            SaTokenSecurityProperties ddd4jSaTokenSecurityProperties() {
                return new SaTokenSecurityProperties();
            }

            @Bean(destroyMethod = "close")
            SaTokenRuntimeRegistration ddd4jSaTokenSecurityRegistration(SaTokenSecurityProperties properties,
                                                                        StpInterface permissions) {
                return SaTokenRuntimeRegistration.builder().security(properties).customPermissions(permissions).build();
            }

            /** 等待原生 Starter 安装 SaTokenConfig，再应用安全属性，避免被原生默认值覆盖。 */
            @Bean
            SmartInitializingSingleton ddd4jSaTokenRuntimeInitializer(SaTokenRuntimeRegistration registration) {
                return registration::start;
            }
        }

        @Configuration(proxyBeanMethods = false)
        @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
        @ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
        static class ServletConfiguration {

            @Bean
            @ConditionalOnProperty(prefix = PREFIX, name = "annotation-interceptor-enabled", havingValue = "true")
            @ConditionalOnMissingBean(value = SaInterceptor.class, name = "ddd4jSaTokenAnnotationInterceptor")
            MappedInterceptor ddd4jSaTokenAnnotationInterceptor() {
                return new MappedInterceptor(null, new SaInterceptor());
            }

            @Bean
            @ConditionalOnMissingBean(SaTokenExceptionHandler.class)
            SaTokenServletExceptionHandler saTokenExceptionHandler() {
                return new SaTokenServletExceptionHandler();
            }
        }
    }
}
