package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.adapter.http.spring.CatalogCache;
import io.ddd4j.boot.sample.trade.adapter.http.spring.CatalogManagementController;
import io.ddd4j.boot.sample.trade.adapter.http.spring.TradeOperationInterceptor;
import io.ddd4j.boot.sample.trade.app.CatalogService;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.web.core.auth.WebAccessPolicy;
import java.time.Clock;
import java.util.Objects;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.servlet.handler.MappedInterceptor;

/** 四个 MVC 入口共用事务、仓储、缓存与审计。只导入明确列出的控制器。 */
@Configuration(proxyBeanMethods = false)
@Import({CatalogNameLookup.class, CatalogController.class, CatalogManagementController.class, CatalogErrors.class,
        JpaCatalogTransactions.class, MybatisCatalogTransactions.class, MybatisPlusCatalogTransactions.class})
public class CatalogConfiguration {

    /** 装配 WebMVC 各入口共用的事务、仓储、缓存和审计组件。 */
    public CatalogConfiguration() {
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
    MappedInterceptor auditOperations(ApplicationEventPublisher publisher) {
        return new MappedInterceptor(new String[]{"/api/**", "/orders/catalog/**"},
                new TradeOperationInterceptor(publisher));
    }

    /** 原生会话由交易权限拦截器检查，拒绝把带鉴权的启动参数误用于匿名入口。 */
    @Bean
    WebAccessPolicy webAccessPolicy(@Value("${catalog.auth}") String auth,
                                    ObjectProvider<CatalogAuthentication> providers) {
        CatalogAuthentication provider = providers.getIfAvailable();
        String expected = Objects.isNull(provider) ? "local" : provider.provider();
        if (!expected.equals(auth)) {
            throw new IllegalArgumentException("当前 MVC 入口只接受 catalog.auth=" + expected);
        }
        return WebAccessPolicy.disabled();
    }
}
