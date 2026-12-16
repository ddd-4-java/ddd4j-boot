package io.ddd4j.boot.sample.catalog;

import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.kit.lang.StrKit;
import io.ddd4j.boot.sample.trade.adapter.http.spring.TradeAccessInterceptor;
import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMembership;
import io.ddd4j.boot.sample.trade.bootstrap.auth.TradeRealm;
import io.ddd4j.boot.sample.trade.bootstrap.rbac.RbacConfig;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.subject.support.SubjectThreadState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.handler.MappedInterceptor;

/** 两个原生认证引擎共用成员关系和交易权限。只有选中的引擎注册请求拦截器。 */
public abstract class CatalogAuthentication {
    @Bean
    RbacService accounts(@Value("${catalog.auth}") String provider,
                         @Value("${catalog.reader-password}") String reader,
                         @Value("${catalog.writer-password}") String writer) {
        if (StrKit.isBlank(reader) || StrKit.isBlank(writer) || reader.equals(writer)) {
            throw new IllegalArgumentException("请为两个示例角色分别设置不同的非空口令");
        }
        RbacService accounts = RbacConfig.springAccounts("shiro".equals(provider));
        accounts.updateUser("alice", null, reader, null, null);
        accounts.updateUser("writer", null, writer, null, null);
        return accounts;
    }

    @Bean
    TradeMembership tradeMembership(RbacService accounts, @Value("${catalog.tenant:shop-a}") String tenant) {
        return RbacConfig.springMembers(accounts, tenant);
    }

    @Bean
    MappedInterceptor tradePermissions(SubjectProvider subjects, TradeMembership members) {
        TradeAccessInterceptor guard = new TradeAccessInterceptor(subjects, members) {
            @Override
            protected void checkPermission(String permission) {
                if (!subjects.getSubject().isPermitted(permission)) {
                    throw new AuthorizationException("没有交易操作权限");
                }
            }
        };
        return new MappedInterceptor(new String[]{"/api/**", "/orders/catalog/**", "/auth/**"},
                new String[]{"/auth/login"}, guard);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "catalog.auth", havingValue = "satoken")
    @Import(SessionController.class)
    static class SaToken extends CatalogAuthentication {
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "catalog.auth", havingValue = "shiro")
    @Import(SessionController.class)
    static class Shiro extends CatalogAuthentication {
        @Bean(destroyMethod = "destroy")
        DefaultSecurityManager securityManager(RbacService accounts) {
            return new DefaultSecurityManager(new TradeRealm(accounts, true));
        }

        /** 请求携带的 Bearer 只作为会话 ID，不从请求头构造用户或权限。 */
        @Bean
        Filter shiroScope(DefaultSecurityManager manager) {
            return (request, response, chain) -> {
                HttpServletRequest http = (HttpServletRequest) request;
                String authorization = http.getHeader("Authorization");
                Subject.Builder builder = new Subject.Builder(manager);
                if (StrKit.hasText(authorization) && authorization.regionMatches(true, 0, "Bearer ", 0, 7)
                        && !"/auth/login".equals(http.getServletPath())) {
                    builder.sessionId(authorization.substring(7).trim());
                }
                SubjectThreadState state = new SubjectThreadState(builder.buildSubject());
                state.bind();
                try {
                    chain.doFilter(request, response);
                } finally {
                    state.restore();
                }
            };
        }
    }
}
