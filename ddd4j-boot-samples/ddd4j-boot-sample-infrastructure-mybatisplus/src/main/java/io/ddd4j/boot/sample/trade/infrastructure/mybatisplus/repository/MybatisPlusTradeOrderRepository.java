package io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.repository;

import io.ddd4j.data.mybatisplus.repository.MybatisAggregateRepository;
import io.ddd4j.boot.sample.trade.domain.trade.model.TradeOrder;
import io.ddd4j.boot.sample.trade.domain.trade.query.TradeOrderQuery;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeOrderRepository;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.entity.TradeOrderPO;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.mapper.TradeOrderMapper;

/**
 * MyBatis-Plus 的订单快照与状态变更仓储。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 * @since 2.0.x
 */
public interface MybatisPlusTradeOrderRepository extends TradeOrderRepository,
        MybatisAggregateRepository<TradeOrderMapper, TradeOrder, TradeOrderPO, TradeOrderQuery, Long> {
}
