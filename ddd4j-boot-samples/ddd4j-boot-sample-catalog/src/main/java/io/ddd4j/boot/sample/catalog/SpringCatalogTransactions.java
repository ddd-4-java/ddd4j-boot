package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Function;

/** 一次应用调用持有一个 Spring 事务。租户覆盖提交和回滚全过程，结束后恢复调用方的上下文。 */
@RequiredArgsConstructor
abstract class SpringCatalogTransactions implements TradeSession.Transactions {
    private final TransactionTemplate transactions;

    @Override
    public final <T> T execute(String tenant, Function<TradeSession, T> work) {
        // CatalogService 在 execute 返回后立即发布事件，此时订单必须已经提交。
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("商品交易必须拥有提交边界，请在外层事务之外调用");
        }
        return CatalogDatabase.execute(tenant, () -> transactions.execute(status -> inSession(tenant, work)));
    }

    abstract <T> T inSession(String tenant, Function<TradeSession, T> work);
}
