package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.bootstrap.auth.TradeRealm;
import io.ddd4j.kit.lang.StrKit;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.shiro.mgt.DefaultSecurityManager;
import org.apache.shiro.subject.Subject;
import org.apache.shiro.subject.support.SubjectThreadState;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** 使用 Shiro 会话的交易入口。 */
@SpringBootConfiguration
// 同一个 JAR 包含三种实现，只有选择 JPA 时才创建实体管理器工厂。
@EnableAutoConfiguration(excludeName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@Import({CatalogConfiguration.class, CatalogCqrsConfiguration.class, SessionController.class})
public class CatalogShiroApplication extends CatalogAuthentication {

    /** 创建使用 Shiro 会话的 WebMVC 启动配置。 */
    public CatalogShiroApplication() {
    }
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(CatalogShiroApplication.class, args);
    }

    @Override
    String provider() {
        return "shiro";
    }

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
