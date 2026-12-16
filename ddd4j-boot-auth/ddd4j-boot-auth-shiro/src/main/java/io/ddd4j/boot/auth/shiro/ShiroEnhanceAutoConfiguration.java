package io.ddd4j.boot.auth.shiro;

import io.ddd4j.auth.shiro.subject.ShiroSubjectProvider;
import io.ddd4j.auth.spring.shiro.ShiroExceptionHandler;
import io.ddd4j.core.subject.SubjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

/**
 * Apache Shiro Spring Boot 深度整合自动装配（从 ddd4j-auth-shiro 迁入的 WebShiroBizConfiguration）。
 *
 * <p>提供：
 * <ul>
 *   <li>{@code SubjectProvider}（ShiroSubjectProvider，确保 Shiro 适配生效）</li>
 * </ul>
 *
 * <p>Shiro 的异常处理由本 Boot 自动配置按 Servlet Web 环境显式注册。
 *
 * <p>原 {@code WebShiroBizConfiguration}（@Configuration）已从 ddd4j-auth-shiro 迁出，
 * 因为它依赖 Spring，违反"auth-shiro 纯 Java"约束。本类是其 Spring Boot 整合版。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@AutoConfiguration
@ConditionalOnClass(name = "org.apache.shiro.SecurityUtils")
@ConditionalOnProperty(prefix = "ddd4j.auth", name = "provider", havingValue = "shiro", matchIfMissing = true)
public class ShiroEnhanceAutoConfiguration {

    /**
     * 创建 Shiro 自动配置，供 Spring 装配主体提供器及 Servlet 异常处理器。
     */
    public ShiroEnhanceAutoConfiguration() {
    }

    /**
     * Shiro SubjectProvider（覆盖默认装配）。
     *
     * @return Shiro 主体提供者
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.auth.shiro", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(SubjectProvider.class)
    public SubjectProvider shiroSubjectProvider() {
        return new ShiroSubjectProvider();
    }

    /**
     * Shiro exception handler for servlet applications.
     *
     * @return Shiro 异常处理器
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.auth.shiro", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean(ShiroExceptionHandler.class)
    public ShiroExceptionHandler shiroExceptionHandler() {
        return new ShiroExceptionHandler();
    }

}
