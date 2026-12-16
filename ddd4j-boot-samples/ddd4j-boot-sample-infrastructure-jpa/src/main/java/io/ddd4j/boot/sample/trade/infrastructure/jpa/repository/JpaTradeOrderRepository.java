package io.ddd4j.boot.sample.trade.infrastructure.jpa.repository;

import io.ddd4j.data.jpa.repository.JpaAggregateRepository;
import io.ddd4j.boot.sample.trade.domain.trade.model.TradeOrder;
import io.ddd4j.boot.sample.trade.domain.trade.query.TradeOrderQuery;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeOrderRepository;
import io.ddd4j.boot.sample.trade.infrastructure.jpa.entity.TradeOrderEntity;

/**
 * JPA 的订单快照与状态变更仓储。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
public interface JpaTradeOrderRepository extends TradeOrderRepository,
        JpaAggregateRepository<TradeOrder, TradeOrderEntity, TradeOrderQuery, Long> {
}
