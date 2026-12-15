package io.ddd4j.boot.sample.catalog;

import io.ddd4j.core.cqrs.command.CommandBus;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.sample.adapter.http.endpoint.CatalogCqrs;
import io.ddd4j.sample.adapter.http.spring.CatalogCache;
import io.ddd4j.sample.adapter.http.spring.CatalogManagementController;
import io.ddd4j.sample.adapter.http.spring.TradeOperationInterceptor;
import io.ddd4j.sample.app.CatalogService;
import io.ddd4j.sample.app.executor.CatalogCommands;
import io.ddd4j.sample.bootstrap.CatalogRuntime;
import io.ddd4j.sample.domain.trade.repository.TradeSession;
import io.ddd4j.sample.infrastructure.jpa.JpaTradeSession;
import io.ddd4j.sample.infrastructure.mybatis.MybatisTradeSession;
import io.ddd4j.sample.infrastructure.mybatisplus.MybatisPlusTradeSession;
import io.ddd4j.web.core.auth.WebAccessPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.handler.MappedInterceptor;

import javax.sql.DataSource;
import java.time.Clock;

/** 仅装配宿主。仓储、事务边界、业务命令和 HTTP 契约均由共享模块提供。 */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({CatalogController.class, CatalogManagementController.class, CatalogCqrsController.class,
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

    enum Persistence { JPA, MYBATIS, MYBATISPLUS }

    /** 由服务关闭唯一的事务资源。直接选适配器，启动不执行示例 DDL。 */
    @Bean(destroyMethod = "")
    TradeSession.Transactions transactions(DataSource source,
            @Value("${catalog.persistence:mybatis}") Persistence persistence) {
        switch (persistence) {
            case JPA:
                return new JpaTradeSession().transactions(source);
            case MYBATISPLUS:
                return new MybatisPlusTradeSession().transactions(source);
            case MYBATIS:
                return new MybatisTradeSession().transactions(source);
            default:
                throw new IllegalArgumentException("未知持久化实现");
        }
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
