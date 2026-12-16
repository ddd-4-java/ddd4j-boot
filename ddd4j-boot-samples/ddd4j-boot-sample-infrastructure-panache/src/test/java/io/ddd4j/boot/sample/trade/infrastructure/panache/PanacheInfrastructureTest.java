package io.ddd4j.boot.sample.trade.infrastructure.panache;

import io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.GoodsSkuEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.GoodsSpuEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.TradeOrderEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.entity.TradeOrderItemEntity;
import io.ddd4j.boot.sample.trade.infrastructure.panache.repository.GoodsSpuRows;
import io.ddd4j.boot.sample.trade.infrastructure.panache.repository.TradeOrderRows;
import io.quarkus.arc.Unremovable;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.jboss.jandex.AnnotationInstance;
import org.jboss.jandex.ClassInfo;
import org.jboss.jandex.DotName;
import org.jboss.jandex.Index;
import org.jboss.jandex.IndexReader;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Iterator;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * <p>验证 Panache 模块交给 Quarkus 的服务声明和构建索引。Arc 仓储解析和 JTA 提交由宿主测试覆盖。</p>
 */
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
    void indexesPanacheEntitiesAndRepositories() throws IOException {
        // 依赖包也可能包含同名索引，只读取本模块的构建产物。
        URL location = PanacheTradeSession.class.getProtectionDomain().getCodeSource().getLocation();
        try (URLClassLoader module = new URLClassLoader(new URL[]{location}, null);
             InputStream stream = module.getResourceAsStream("META-INF/jandex.idx")) {
            assertNotNull(stream, "Panache 模块缺少 META-INF/jandex.idx");
            Index index = new IndexReader(stream).read();

            assertNotNull(index.getClassByName(PanacheTradeSession.class));
            assertEntity(index, GoodsSpuEntity.class, "goods_spu");
            assertEntity(index, GoodsSkuEntity.class, "goods_sku");
            assertEntity(index, TradeOrderEntity.class, "trade_order");
            assertEntity(index, TradeOrderItemEntity.class, "trade_order_item");
            assertRowRepository(index, GoodsSpuRows.class);
            assertRowRepository(index, TradeOrderRows.class);
        }
    }

    private static void assertEntity(Index index, Class<?> entityType, String tableName) {
        ClassInfo entity = index.getClassByName(entityType);
        assertNotNull(entity, entityType.getName());
        assertTrue(entity.hasDeclaredAnnotation(Entity.class), entityType.getName());
        AnnotationInstance table = entity.declaredAnnotation(Table.class);
        assertNotNull(table, entityType.getName());
        assertNotNull(table.value("name"), entityType.getName());
        assertEquals(tableName, table.value("name").asString(), entityType.getName());
    }

    private static void assertRowRepository(Index index, Class<?> repositoryType) {
        ClassInfo repository = index.getClassByName(repositoryType);
        assertNotNull(repository, repositoryType.getName());
        assertTrue(repository.hasDeclaredAnnotation(ApplicationScoped.class), repositoryType.getName());
        assertTrue(repository.hasDeclaredAnnotation(Unremovable.class), repositoryType.getName());
        assertTrue(repository.interfaceNames().contains(DotName.createSimple(PanacheRepositoryBase.class.getName())),
                repositoryType.getName());
    }
}
