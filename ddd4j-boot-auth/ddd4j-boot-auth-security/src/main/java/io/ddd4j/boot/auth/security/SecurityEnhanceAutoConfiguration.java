package io.ddd4j.boot.auth.security;

import io.ddd4j.auth.security.handler.SecurityExceptionHandler;
import io.ddd4j.auth.security.subject.SecuritySubjectProvider;
import io.ddd4j.core.subject.SubjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Spring Security Spring Boot 深度整合自动装配。
 *
 * <p>提供：
 * <ul>
 *   <li>{@code PasswordEncoder}（BCrypt，Spring Security 标准）</li>
 *   <li>{@code SubjectProvider}（SecuritySubjectProvider，确保 Spring Security 适配生效）</li>
 * </ul>
 *
 * <p>Spring Security 的异常处理由本 Boot 自动配置按 Servlet Web 环境显式注册。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@AutoConfiguration
@ConditionalOnClass(name = "org.springframework.security.core.context.SecurityContextHolder")
@ConditionalOnProperty(prefix = "ddd4j.auth", name = "provider", havingValue = "security", matchIfMissing = true)
public class SecurityEnhanceAutoConfiguration {

    /**
     * 创建 Spring Security 自动配置，供 Spring 装配密码编码器和主体提供器。
     */
    public SecurityEnhanceAutoConfiguration() {
    }

    /**
     * 密码加密工具（BCrypt，Spring Security 标准）。
     *
     * @return 密码编码器
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.auth.security", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(PasswordEncoder.class)
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(6);
    }

    /**
     * Spring Security SubjectProvider（覆盖默认装配）。
     *
     * @return Spring Security 主体提供者
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.auth.security", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnMissingBean(SubjectProvider.class)
    public SubjectProvider securitySubjectProvider() {
        return new SecuritySubjectProvider();
    }

    /**
     * Spring Security exception handler for servlet applications.
     *
     * @return 认证与授权异常处理器
     */
    @Bean
    @ConditionalOnProperty(prefix = "ddd4j.auth.security", name = "enabled", havingValue = "true", matchIfMissing = true)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean(SecurityExceptionHandler.class)
    public SecurityExceptionHandler securityExceptionHandler() {
        return new SecurityExceptionHandler();
    }

}
