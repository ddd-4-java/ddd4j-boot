package io.ddd4j.boot.sample.reactive.auth;

import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMembership;
import io.ddd4j.boot.sample.trade.bootstrap.rbac.RbacConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.util.StringUtils;

/** 仅由两个鉴权入口显式导入，沿用同步交易示例的账号、角色和租户关系。 */
@Configuration(proxyBeanMethods = false)
@Import({ReactiveSessionController.class, TradePermissionAdvice.class})
public class ReactiveAuthentication {

    /** 装配 WebFlux 登录、会话校验和权限检查所需的组件。 */
    public ReactiveAuthentication() {
    }
    @Bean
    RbacService accounts(@Value("${catalog.auth}") String provider,
                         @Value("${catalog.reader-password}") String reader,
                         @Value("${catalog.writer-password}") String writer) {
        if (!StringUtils.hasText(reader) || !StringUtils.hasText(writer) || reader.equals(writer)) {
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
}
