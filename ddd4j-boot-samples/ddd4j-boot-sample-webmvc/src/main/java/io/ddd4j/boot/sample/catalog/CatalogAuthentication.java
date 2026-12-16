package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.adapter.http.spring.TradeAccessInterceptor;
import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMembership;
import io.ddd4j.boot.sample.trade.bootstrap.rbac.RbacConfig;
import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.kit.lang.StrKit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.web.servlet.handler.MappedInterceptor;

/** 两个原生认证引擎共用成员关系和交易权限。只有选中的引擎注册请求拦截器。 */
public abstract class CatalogAuthentication {

    /** 为 WebMVC 鉴权入口装配共享的成员关系和交易权限规则。 */
    public CatalogAuthentication() {
    }
    abstract String provider();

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
}
