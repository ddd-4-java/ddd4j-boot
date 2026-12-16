package io.ddd4j.boot.sample.trade.infrastructure.panache.repository;

import io.ddd4j.data.panache.repository.PanacheAggregateRepository;
import io.ddd4j.boot.sample.trade.domain.trade.model.TradeOrder;
import io.ddd4j.boot.sample.trade.domain.trade.query.TradeOrderQuery;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeOrderRepository;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.TradeOrderEntity;

/**
 * Panache 的订单快照与状态变更仓储。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
public interface PanacheTradeOrderRepository extends TradeOrderRepository,
        PanacheAggregateRepository<TradeOrder, TradeOrderEntity, TradeOrderQuery, Long> {
}
