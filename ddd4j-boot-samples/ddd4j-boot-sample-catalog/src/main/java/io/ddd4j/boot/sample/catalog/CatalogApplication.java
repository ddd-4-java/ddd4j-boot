package io.ddd4j.boot.sample.catalog;

import io.ddd4j.core.cqrs.command.CommandBus;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.boot.sample.trade.adapter.http.endpoint.CatalogCqrs;
import io.ddd4j.boot.sample.trade.adapter.http.spring.CatalogCache;
import io.ddd4j.boot.sample.trade.adapter.http.spring.CatalogManagementController;
import io.ddd4j.boot.sample.trade.adapter.http.spring.TradeOperationInterceptor;
import io.ddd4j.boot.sample.trade.app.CatalogService;
import io.ddd4j.boot.sample.trade.app.executor.CatalogCommands;
import io.ddd4j.boot.sample.trade.bootstrap.CatalogRuntime;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.web.core.auth.WebAccessPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.handler.MappedInterceptor;

import java.time.Clock;

/** 宿主为本地交易仓储提供 Spring 事务和资源，装配命令与 HTTP 端点。 */
@SpringBootConfiguration
// 同一个 JAR 包含三种实现，只有选择 JPA 时才创建实体管理器工厂。
@EnableAutoConfiguration(exclude = HibernateJpaAutoConfiguration.class)
@Import({CatalogController.class, CatalogManagementController.class, CatalogCqrsController.class,
        JpaCatalogTransactions.class, MybatisCatalogTransactions.class, MybatisPlusCatalogTransactions.class,
        CatalogErrors.class, CatalogAuthentication.Shiro.class, CatalogAuthentication.SaToken.class})
public class CatalogApplication {
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(CatalogApplication.class, args);
    }

    @Bean(destroyMethod = "close")
    CatalogService catalogService(TradeSession.Transactions transactions, DomainEventPublisher publisher) {
        return new CatalogService(transactions, publisher, Clock.systemUTC());
    }

    @Bean(destroyMethod = "close")
    CatalogCache catalogCache() {
        return new CatalogCache();
    }

    @Bean
    CatalogCommands catalogCommands(CatalogService service) {
        return new CatalogCommands(service);
    }

    /** CommandBus 由 Boot 汇集执行器。普通查询与投影读取共用同一个服务。 */
    @Bean(destroyMethod = "")
    CatalogCqrs catalogCqrs(CatalogService service, CommandBus bus) {
        return CatalogRuntime.cqrs(CatalogRuntime.fromService(service), bus);
    }

    @Bean
    MappedInterceptor auditOperations(ApplicationEventPublisher publisher) {
        return new MappedInterceptor(new String[]{"/api/**", "/orders/catalog/**"},
                new TradeOperationInterceptor(publisher));
    }

    /** 原生会话由交易权限拦截器检查，避免重复要求框架 Bearer 凭据。 */
    @Bean
    WebAccessPolicy webAccessPolicy(@Value("${catalog.auth}") String auth) {
        if (!"local".equals(auth) && !"shiro".equals(auth) && !"satoken".equals(auth)) {
            throw new IllegalArgumentException("catalog.auth 仅接受 local、shiro 或 satoken");
        }
        return WebAccessPolicy.disabled();
    }
}
