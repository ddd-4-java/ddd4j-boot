package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.util.SaTokenConsts;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.constant.ContextConstants;
import io.ddd4j.core.context.ThreadContext;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.data.datascope.DataScopeProvider;
import io.ddd4j.data.datascope.RequiresDataPermissionsValidator;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintValidator;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.validation.ValidationConfigurationCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.validation.beanvalidation.SpringConstraintValidatorFactory;
import org.springframework.web.servlet.AsyncHandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Objects;

/**
 * Servlet 中可信数据身份、权限策略和审计的可选装配。
 */
@AutoConfiguration(before = SaTokenEnhanceAutoConfiguration.class,
        beforeName = "io.ddd4j.boot.data.datascope.Ddd4jDataScopeAutoConfiguration")
@ConditionalOnClass(name = {"cn.dev33.satoken.stp.StpUtil", "org.springframework.web.servlet.DispatcherServlet"})
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "ddd4j.auth.satoken", name = "data-context-enabled", havingValue = "true")
public class SaTokenDataContextAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(SubjectProvider.class)
    SubjectProvider saTokenDataSubjectProvider() {
        return new SaTokenDataSubjectProvider();
    }

    @Bean
    FilterRegistrationBean<SaTokenDataContextFilter> saTokenDataContextFilter(
            ObjectMapper json, ApplicationEventPublisher events) {
        FilterRegistrationBean<SaTokenDataContextFilter> registration =
                new FilterRegistrationBean<>(new SaTokenDataContextFilter(json, events));
        registration.setOrder(SaTokenConsts.SA_TOKEN_CONTEXT_FILTER_ORDER + 1);
        return registration;
    }

    @Bean
    WebMvcConfigurer saTokenDataContextConfigurer() {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                // 在通用 WebMVC 上下文建立后，替换原始租户头所写入的三个字段。
                registry.addInterceptor(new DataContextInterceptor()).order(Ordered.LOWEST_PRECEDENCE);
            }
        };
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(DataScopeProvider.class)
    @ConditionalOnProperty(prefix = "ddd4j.datascope", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class DataScopeConfiguration {

        @Bean
        ValidationConfigurationCustomizer saTokenDataScopeValidation(
                DataScopeProvider provider, AutowireCapableBeanFactory beanFactory) {
            return configuration -> configuration.constraintValidatorFactory(new SpringConstraintValidatorFactory(beanFactory) {
                @Override
                public <T extends ConstraintValidator<?, ?>> T getInstance(Class<T> type) {
                    if (type == RequiresDataPermissionsValidator.class) {
                        return type.cast(new RequiresDataPermissionsValidator(provider));
                    }
                    return super.getInstance(type);
                }

                @Override
                public void releaseInstance(ConstraintValidator<?, ?> instance) {
                    if (instance.getClass() != RequiresDataPermissionsValidator.class) {
                        super.releaseInstance(instance);
                    }
                }
            });
        }

        @Bean
        @ConditionalOnMissingBean(DataScopeProvider.class)
        DataScopeProvider saTokenDataScopeProvider() {
            return (type, value) -> {
                SaTokenDataIdentity identity = SaTokenDataIdentity.current();
                String requested = SaTokenDataIdentity.identifier(value);
                if (Objects.isNull(identity) || Objects.isNull(type) || Objects.isNull(requested)) {
                    return false;
                }
                return switch (type) {
                    case "tenant" -> identity.getTenantId().equals(requested);
                    case "application" -> identity.getAppId().equals(requested);
                    case "user" -> identity.getUserId().equals(requested);
                    default -> false;
                };
            };
        }
    }

    private static final class DataContextInterceptor implements AsyncHandlerInterceptor {

        private static final String SCOPE_ATTRIBUTE = DataContextInterceptor.class.getName() + ".scope";

        @Override
        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
            ThreadContext.Scope scope = ThreadContext.open();
            request.setAttribute(SCOPE_ATTRIBUTE, scope);
            SaTokenDataIdentity identity = (SaTokenDataIdentity) request.getAttribute(
                    SaTokenDataContextFilter.IDENTITY_ATTRIBUTE);
            ThreadContext.put(SaTokenDataIdentity.class, identity);
            ThreadContext.set(ContextConstants.TENANT_ID, Objects.nonNull(identity) ? identity.getTenantId() : null);
            ThreadContext.set(ContextConstants.APP_ID, Objects.nonNull(identity) ? identity.getAppId() : null);
            ThreadContext.set(ContextConstants.USER_ID, Objects.nonNull(identity) ? identity.getUserId() : null);
            return true;
        }

        @Override
        public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                    Exception exception) {
            close(request);
        }

        @Override
        public void afterConcurrentHandlingStarted(HttpServletRequest request, HttpServletResponse response,
                                                   Object handler) {
            close(request);
        }

        private static void close(HttpServletRequest request) {
            if (request.getAttribute(SCOPE_ATTRIBUTE) instanceof ThreadContext.Scope scope) {
                scope.close();
                request.removeAttribute(SCOPE_ATTRIBUTE);
            }
        }
    }
}
