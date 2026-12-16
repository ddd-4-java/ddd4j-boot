package io.ddd4j.boot.sample.reactive;

import io.ddd4j.core.ddd.event.DomainEventPublisher;
import io.ddd4j.data.r2dbc.transaction.R2dbcTransactions;
import io.ddd4j.boot.sample.trade.adapter.http.endpoint.ReactiveCatalogApi;
import io.ddd4j.boot.sample.trade.bootstrap.ReactiveCatalogRuntime;
import io.ddd4j.boot.sample.trade.infrastructure.r2dbc.R2dbcTradeSession;
import io.ddd4j.web.core.auth.WebAccessPolicy;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/** 连接工厂和事务组件由 Starter 管理，HTTP 边界负责订阅。 */
@SpringBootApplication
public class ReactiveCatalogApplication {
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ReactiveCatalogApplication.class, args);
    }

    @Bean
    R2dbcTradeSession tradeSession(R2dbcTransactions transactions) {
        return R2dbcTradeSession.managed(transactions);
    }

    @Bean
    ReactiveCatalogApi reactiveCatalogApi(R2dbcTradeSession session, DomainEventPublisher publisher) {
        return ReactiveCatalogRuntime.start(session, publisher);
    }

    /** 仅供本机演示，身份鉴权示例见 MVC 模块。 */
    @Bean
    WebAccessPolicy webAccessPolicy() {
        return WebAccessPolicy.disabled();
    }
}
