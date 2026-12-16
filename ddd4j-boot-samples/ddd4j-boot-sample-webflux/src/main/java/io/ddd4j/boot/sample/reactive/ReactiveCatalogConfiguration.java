package io.ddd4j.boot.sample.reactive;

import io.ddd4j.boot.sample.trade.adapter.http.endpoint.ReactiveCatalogApi;
import io.ddd4j.boot.sample.trade.bootstrap.ReactiveCatalogRuntime;
import io.ddd4j.boot.sample.trade.infrastructure.r2dbc.R2dbcTradeSession;
import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.data.r2dbc.transaction.R2dbcTransactions;
import io.ddd4j.web.core.auth.WebAccessPolicy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

/** 四个 WebFlux 入口共享受管连接、事务和交易服务，各入口显式装配附加端点。 */
@Configuration(proxyBeanMethods = false)
@Import(ReactiveCatalogTradeController.class)
public class ReactiveCatalogConfiguration {

    /** 装配 WebFlux 各入口共用的连接、事务和交易服务。 */
    public ReactiveCatalogConfiguration() {
    }
    @Bean
    R2dbcTradeSession tradeSession(R2dbcTransactions transactions) {
        return R2dbcTradeSession.managed(transactions);
    }

    @Bean
    ReactiveCatalogApi reactiveCatalogApi(R2dbcTradeSession session, DomainEventPublisher publisher) {
        return ReactiveCatalogRuntime.start(session, publisher);
    }

    /** 原生鉴权入口通过交易权限校验会话，避免重复要求框架令牌。 */
    @Bean
    WebAccessPolicy webAccessPolicy() {
        return WebAccessPolicy.disabled();
    }
}
