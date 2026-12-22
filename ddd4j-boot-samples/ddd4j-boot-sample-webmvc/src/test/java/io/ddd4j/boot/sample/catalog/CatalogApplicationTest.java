package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.sample.trade.domain.goods.model.GoodsSku;
import io.ddd4j.boot.sample.trade.domain.goods.model.GoodsSpu;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.boot.sample.trade.testkit.CatalogPersistenceAssertions;
import io.ddd4j.core.constant.ContextConstants;
import io.ddd4j.core.context.ThreadContext;
import jakarta.persistence.EntityManagerFactory;
import java.util.NoSuchElementException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogApplicationTest extends CatalogServerFixture {
    @ParameterizedTest
    @ValueSource(strings = {"mybatis", "jpa", "mybatisplus"})
    void sharesStorageAndHttpContracts(String adapter) {
        try (ConfigurableApplicationContext context = application(CatalogApplication.class, adapter, "local").run()) {
            boolean jpa = "jpa".equals(adapter);
            assertEquals(jpa ? 1 : 0, context.getBeansOfType(EntityManagerFactory.class).size());
            assertEquals(jpa ? 0 : 1, context.getBeansOfType(SqlSessionTemplate.class).size());
            TradeSession.Transactions transactions = context.getBean(TradeSession.Transactions.class);
            verifySpringTransaction(transactions, context.getBean(PlatformTransactionManager.class), adapter);
            CatalogPersistenceAssertions.verify(transactions);
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            new CatalogRequests(port).verifyTransactions(adapter);
            CatalogNameLookup lookup = context.getBean(CatalogNameLookup.class);
            assertEquals("Lunch", lookup.lookup(adapter, "LUNCH").getData());
            assertEquals(41001, lookup.lookup("other", "LUNCH").getCode());
        }
    }

    private void verifySpringTransaction(TradeSession.Transactions transactions,
                                         PlatformTransactionManager manager, String tenant) {
        try (ThreadContext.Scope request = ThreadContext.open()) {
            ThreadContext.set(ContextConstants.TENANT_ID, "caller");
            IllegalStateException rollback = new IllegalStateException("写入子项后回滚");
            assertSame(rollback, assertThrows(IllegalStateException.class, () -> transactions.execute(tenant, session -> {
                assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
                assertEquals(tenant, ThreadContext.get(ContextConstants.TENANT_ID));
                GoodsSku sku = GoodsSku.unlimited(tenant, "ROLLBACK-SKU", "Lunch", 100L);
                session.goods().save(GoodsSpu.listPackage(tenant, "ROLLBACK", "Lunch", 7L, sku));
                throw rollback;
            })));
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertEquals("caller", ThreadContext.get(ContextConstants.TENANT_ID));
            assertThrows(NoSuchElementException.class, () -> transactions.execute(tenant,
                    session -> session.goods().findByCode("ROLLBACK")));

            // 应用服务在 execute 返回后发布事件。不能在外层事务提交前返回成功结果。
            new TransactionTemplate(manager).executeWithoutResult(status ->
                    assertThrows(IllegalStateException.class, () -> transactions.execute(tenant, session -> null)));
            assertEquals("caller", ThreadContext.get(ContextConstants.TENANT_ID));
        }
    }
}
