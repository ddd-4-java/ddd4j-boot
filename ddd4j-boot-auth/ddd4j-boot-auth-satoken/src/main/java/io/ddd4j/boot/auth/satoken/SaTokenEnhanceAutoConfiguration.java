package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.strategy.SaAnnotationStrategy;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import io.ddd4j.auth.satoken.handler.SaInternalCheckHandler;
import io.ddd4j.auth.satoken.handler.SaMixCheckLoginHandler;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectDataBridge;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectProvider;
import io.ddd4j.auth.spring.AuthSpringConfiguration;
import io.ddd4j.auth.spring.satoken.SaTokenExceptionHandler;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.util.SubjectKit;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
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
import org.springframework.web.servlet.handler.MappedInterceptor;

/**
 * Sa-Token Spring Boot 深度整合自动装配（从 ddd4j-auth-satoken 迁入）。
 *
 * <p>提供：
 * <ul>
 *   <li>注解合并能力（重写 Sa-Token 的 getAnnotation 为 AnnotatedElementUtils.getMergedAnnotation）</li>
 *   <li>{@code SaMixCheckLoginHandler} 注册（多账号混合登录注解处理器）</li>
 *   <li>{@code SaInternalCheckHandler} 注册（内部服务 API Key 注解处理器）</li>
 *   <li>{@code SubjectProvider} 注册（SubjectKit 全局注册中心写入）</li>
 * </ul>
 *
 * <p>本类依赖 Spring（@AutoConfiguration / @Bean / InitializingBean），
 * 因此从 ddd4j-auth-satoken（纯 Java）迁出到 ddd4j-boot-auth-satoken（Spring Boot 整合层）。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@AutoConfiguration
@ConditionalOnClass(name = "cn.dev33.satoken.stp.StpUtil")
@Import(AuthSpringConfiguration.class)
public class SaTokenEnhanceAutoConfiguration implements InitializingBean {

    private static final String PROPERTIES_PREFIX = "ddd4j.auth.satoken";

    @Override
    public void afterPropertiesSet() {
        // 重写 Sa-Token 的注解处理器，增加注解合并功能
        SaAnnotationStrategy.instance.getAnnotation = AnnotatedElementUtils::getMergedAnnotation;
    }

    /**
     * 显式注册 ddd4j 扩展注解处理器，避免依赖框架自动发现策略。
     */
    @Bean
    @ConditionalOnMissingBean(name = "ddd4jSaTokenAnnotationHandlerRegistrar")
    public InitializingBean ddd4jSaTokenAnnotationHandlerRegistrar(
            SaMixCheckLoginHandler mixCheckLoginHandler,
            SaInternalCheckHandler internalCheckHandler) {

        return () -> {
            SaAnnotationStrategy.instance.registerAnnotationHandler(mixCheckLoginHandler);
            SaAnnotationStrategy.instance.registerAnnotationHandler(internalCheckHandler);
        };
    }

    /**
     * 多账号混合登录注解处理器。
     */
    @Bean
    @ConditionalOnMissingBean
    public SaMixCheckLoginHandler saMixCheckLoginHandler() {
        return new SaMixCheckLoginHandler();
    }

    /**
     * 内部服务 API Key 注解处理器。
     */
    @Bean
    @ConditionalOnMissingBean
    public SaInternalCheckHandler saInternalCheckHandler() {
        return new SaInternalCheckHandler();
    }

    /**
     * Sa-Token SubjectProvider（覆盖 ddd4j-auth-spring 的默认装配，确保 sa-token 优先）。
     */
    @Bean
    @ConditionalOnMissingBean(SubjectProvider.class)
    public SubjectProvider saTokenSubjectProvider() {
        return new SaTokenSubjectProvider();
    }

    /**
     * 由 Ddd4j 数据源提供 Sa-Token 原生角色和权限检查的数据。
     *
     * @return 角色与权限数据桥
     */
    @Bean
    @ConditionalOnMissingBean(StpInterface.class)
    public SaTokenSubjectDataBridge saTokenSubjectDataBridge() {
        return new SaTokenSubjectDataBridge();
    }

    @Bean
    @ConditionalOnBean(SubjectDataProvider.class)
    SaTokenSubjectDataRegistration ddd4jSaTokenSubjectDataRegistration(SubjectDataProvider provider) {
        return new SaTokenSubjectDataRegistration(provider);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(prefix = PROPERTIES_PREFIX, name = "enabled", havingValue = "true")
    @EnableConfigurationProperties
    static class SecurityConfiguration {

        @Bean
        @ConditionalOnMissingBean(SaTokenSecurityProperties.class)
        @ConfigurationProperties(PROPERTIES_PREFIX)
        SaTokenSecurityProperties ddd4jSaTokenSecurityProperties() {
            return new SaTokenSecurityProperties();
        }

        @Bean
        @ConditionalOnMissingBean(StpLogic.class)
        SaTokenSecurityRegistration ddd4jSaTokenSecurityRegistration(SaTokenSecurityProperties properties) {
            return new SaTokenSecurityRegistration(properties);
        }
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    static class ServletConfiguration {

        @Bean
        @ConditionalOnProperty(prefix = PROPERTIES_PREFIX, name = "annotation-interceptor-enabled", havingValue = "true")
        @ConditionalOnMissingBean(SaInterceptor.class)
        MappedInterceptor ddd4jSaTokenAnnotationInterceptor() {
            return new MappedInterceptor(null, new SaInterceptor());
        }

        @Bean
        @ConditionalOnMissingBean(SaTokenExceptionHandler.class)
        SaTokenServletExceptionHandler saTokenExceptionHandler() {
            return new SaTokenServletExceptionHandler();
        }
    }

    static final class SaTokenSubjectDataRegistration implements InitializingBean, DisposableBean {

        private final SubjectDataProvider provider;
        private SubjectDataProvider previous;
        private boolean registered;

        SaTokenSubjectDataRegistration(SubjectDataProvider provider) {
            this.provider = provider;
        }

        @Override
        public void afterPropertiesSet() {
            previous = SubjectKit.dataProvider;
            if (previous != provider) {
                SubjectKit.setDataProvider(provider);
                registered = true;
            }
        }

        @Override
        public void destroy() {
            if (registered && SubjectKit.dataProvider == provider) {
                SubjectKit.setDataProvider(previous);
            }
        }
    }
}
