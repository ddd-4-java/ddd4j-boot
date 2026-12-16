package io.ddd4j.boot.sample.reactive;

import io.ddd4j.auth.shiro.subject.ShiroSubjectProvider;
import io.ddd4j.boot.sample.reactive.auth.ReactiveAuthentication;
import io.ddd4j.boot.sample.reactive.auth.TradeSessions;
import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.bootstrap.auth.TradeRealm;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.exception.AuthenticationException;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.session.InvalidSessionException;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.subject.support.SubjectThreadState;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;

/** 交易账号通过 Shiro Realm 校验，随后只接受 Bearer 携带的服务端会话 ID。 */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({ReactiveCatalogConfiguration.class, ReactiveAuthentication.class})
public class ReactiveShiroApplication {

    /** 创建通过 Shiro 校验交易账号的 WebFlux 启动配置。 */
    public ReactiveShiroApplication() {
    }
    /**
     * 启动启用原生会话认证的响应式商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ReactiveShiroApplication.class, args);
    }

    @Bean(destroyMethod = "destroy")
    DefaultSecurityManager securityManager(RbacService accounts, @Value("${catalog.auth}") String provider) {
        if (!"shiro".equals(provider)) {
            throw new IllegalArgumentException("此入口要求 catalog.auth=shiro");
        }
        return new DefaultSecurityManager(new TradeRealm(accounts, true));
    }

    @Bean
    TradeSessions shiroSessions(DefaultSecurityManager manager) {
        return new TradeSessions(HttpHeaders.AUTHORIZATION, "Bearer ") {
            @Override
            protected String login(String username, String password) {
                // 仅在本次同步登录期间绑定 Shiro 主体，返回 Reactor 前恢复线程原有状态。
                SubjectThreadState state = new SubjectThreadState(new Subject.Builder(manager).buildSubject());
                state.bind();
                try {
                    AuthPrincipal principal = new AuthPrincipal().setLoginId(username).setUserId(username);
                    return new ShiroSubjectProvider().getSubject().login(AuthRequest.of(username)
                            .setPrincipal(principal).extra("credential", password));
                } finally {
                    state.restore();
                }
            }

            @Override
            protected Session resolve(String token) {
                try {
                    Subject subject = new Subject.Builder(manager).sessionId(token).buildSubject();
                    if (!subject.isAuthenticated()) {
                        throw new AuthenticationException("请先登录");
                    }
                    return new Session(subject.getPrincipal().toString(), subject::isPermitted, subject::logout);
                } catch (InvalidSessionException failure) {
                    throw new AuthenticationException("会话已失效");
                }
            }
        };
    }
}
