package io.ddd4j.boot.sample.reactive;

import cn.dev33.satoken.config.SaTokenConfig;
import cn.dev33.satoken.dao.SaTokenDaoDefaultImpl;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import io.ddd4j.auth.satoken.config.SaTokenRuntimeRegistration;
import io.ddd4j.auth.satoken.config.SaTokenSecurityProperties;
import io.ddd4j.boot.sample.reactive.auth.ReactiveAuthentication;
import io.ddd4j.boot.sample.reactive.auth.TradeSessions;
import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.core.exception.AuthenticationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Import;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** 通过显式令牌调用 Sa-Token，会话与权限查询不依赖 Servlet 或请求线程。 */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({ReactiveCatalogConfiguration.class, ReactiveAuthentication.class})
public class ReactiveSaTokenApplication {

    /** 创建使用 Sa-Token 显式令牌的 WebFlux 启动配置。 */
    public ReactiveSaTokenApplication() {
    }
    /**
     * 启动启用原生会话认证的响应式商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ReactiveSaTokenApplication.class, args);
    }

    /** 示例进程独占内存会话存储，停止服务时由 DDD4J 恢复原生组件。 */
    @Bean(initMethod = "start", destroyMethod = "close")
    SaTokenRuntimeRegistration saTokenRuntime(RbacService accounts, @Value("${catalog.auth}") String provider) {
        if (!"satoken".equals(provider)) {
            throw new IllegalArgumentException("此入口要求 catalog.auth=satoken");
        }
        StpInterface permissions = new StpInterface() {
            @Override
            public List<String> getPermissionList(Object loginId, String loginType) {
                return new ArrayList<>(accounts.listPermissionCodesOfUser(loginId.toString()));
            }

            @Override
            public List<String> getRoleList(Object loginId, String loginType) {
                return new ArrayList<>(accounts.listRoleCodesOfUser(loginId.toString()));
            }
        };
        SaTokenConfig config = new SaTokenConfig().setIsPrint(false).setIsShare(false)
                .setIsReadCookie(false).setIsReadBody(false);
        return SaTokenRuntimeRegistration.builder().nativeConfig(config).security(new SaTokenSecurityProperties())
                .customPermissions(permissions).dao(new SaTokenDaoDefaultImpl()).build();
    }

    @Bean
    @DependsOn("saTokenRuntime")
    TradeSessions saTokenSessions() {
        StpLogic logic = StpUtil.getStpLogic();
        return new TradeSessions("satoken", "") {
            @Override
            protected String login(String username, String password) {
                // 账号口令已经由 RbacService.authenticate 校验，原生引擎仅负责签发令牌。
                return logic.createLoginSession(username);
            }

            @Override
            protected Session resolve(String token) {
                Object user = logic.getLoginIdByToken(token);
                if (Objects.isNull(user)) {
                    throw new AuthenticationException("会话已失效");
                }
                return new Session(user.toString(), permission -> logic.hasPermission(user, permission),
                        () -> logic.logoutByTokenValue(token));
            }
        };
    }
}
