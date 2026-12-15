package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.util.SaTokenConsts;
import io.ddd4j.auth.satoken.subject.SaTokenDataIdentity;
import io.github.easy4j.validation.provider.DataScopeProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 显式开启数据上下文后，只信任令牌会话中的租户、应用和用户。 */
@Configuration(proxyBeanMethods = false)
@Import(SaTokenDataContextAutoConfiguration.AuditBridge.class)
@ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(prefix = "ddd4j.auth.satoken", name = "data-context-enabled", havingValue = "true")
class SaTokenDataContextConfiguration implements WebMvcConfigurer {

    @Bean
    @ConditionalOnMissingBean(name = "saTokenDataContextFilter")
    FilterRegistrationBean<SaTokenDataContextFilter> saTokenDataContextFilter(ApplicationEventPublisher events) {
        FilterRegistrationBean<SaTokenDataContextFilter> registration =
                new FilterRegistrationBean<>(new SaTokenDataContextFilter(events));
        registration.setOrder(SaTokenConsts.SA_TOKEN_CONTEXT_FILTER_ORDER + 1);
        return registration;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 在普通 Web 上下文读取请求头后，按令牌重新覆盖身份。最外层过滤器负责恢复线程。
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                SaTokenDataContextFilter.bind(SaTokenDataIdentity.current());
                return true;
            }
        }).order(Ordered.LOWEST_PRECEDENCE);
    }

    @Configuration(proxyBeanMethods = false)
@Import(SaTokenDataContextAutoConfiguration.AuditBridge.class)
    @ConditionalOnClass(DataScopeProvider.class)
    @ConditionalOnProperty(prefix = "ddd4j.datascope", name = "enabled", havingValue = "true", matchIfMissing = true)
    static class DataScopeConfiguration {

        @Bean
        @ConditionalOnMissingBean
        DataScopeProvider saTokenDataScopeProvider() {
            return SaTokenDataIdentity::permits;
        }
    }
}
