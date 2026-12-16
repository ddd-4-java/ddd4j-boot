package io.ddd4j.boot.sample.trade.infrastructure.panache;

import io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.GoodsSkuEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.GoodsSpuEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.TradeOrderEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.TradeOrderItemEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.repository.GoodsSpuRows;
import io.ddd4j.boot.sample.trade.infrastructure.panache.repository.TradeOrderRows;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import org.junit.jupiter.api.Test;

import javax.persistence.Entity;
import javax.persistence.Table;
import java.util.Iterator;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证 JDK 8 同代 Panache 四表映射和同步适配器声明。 */
class PanacheInfrastructureTest {

    @Test
    void discoversOnlyPanacheTradeSession() {
        Iterator<CatalogDatabase.Adapter> adapters = ServiceLoader.load(
                CatalogDatabase.Adapter.class, PanacheTradeSession.class.getClassLoader()).iterator();

        assertTrue(adapters.hasNext(), "缺少商品交易持久化服务声明");
        assertEquals(PanacheTradeSession.class, adapters.next().getClass());
        assertFalse(adapters.hasNext(), "同一宿主只能发现一个同步持久化适配器");
    }

    @Test
    void mapsPanacheEntitiesAndRepositories() {
        assertEntity(GoodsSpuEntity.class, "goods_spu");
        assertEntity(GoodsSkuEntity.class, "goods_sku");
        assertEntity(TradeOrderEntity.class, "trade_order");
        assertEntity(TradeOrderItemEntity.class, "trade_order_item");
        assertTrue(PanacheRepositoryBase.class.isAssignableFrom(GoodsSpuRows.class));
        assertTrue(PanacheRepositoryBase.class.isAssignableFrom(TradeOrderRows.class));
    }

    private static void assertEntity(Class<?> type, String table) {
        assertTrue(type.isAnnotationPresent(Entity.class));
        Table mapping = type.getAnnotation(Table.class);
        assertNotNull(mapping);
        assertEquals(table, mapping.name());
    }
}
