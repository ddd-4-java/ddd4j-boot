package io.ddd4j.boot.sample.catalog;

import io.ddd4j.boot.data.jpa.JpaRepositoryScope;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase;
import io.ddd4j.boot.sample.trade.infrastructure.jpa.entity.GoodsSpuEntity;
import io.ddd4j.boot.sample.trade.infrastructure.jpa.repository.impl.JpaGoodsSpuRepositoryImpl;
import io.ddd4j.boot.sample.trade.infrastructure.jpa.repository.impl.JpaTradeOrderRepositoryImpl;
import javax.persistence.EntityManagerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.function.Function;

/** JPA 仓储使用当前 Spring 事务中的实体管理器。持久化单元只扫描交易示例实体。 */
@ConditionalOnProperty(name = "catalog.persistence", havingValue = "jpa")
class JpaCatalogTransactions extends SpringCatalogTransactions {
    private final JpaRepositoryScope repositories;

    JpaCatalogTransactions(TransactionTemplate transactions, JpaRepositoryScope repositories) {
        super(transactions);
        this.repositories = repositories;
    }

    @Bean
    static LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource source) {
        LocalContainerEntityManagerFactoryBean factory = new LocalContainerEntityManagerFactoryBean();
        factory.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        factory.setDataSource(source);
        factory.setPackagesToScan(GoodsSpuEntity.class.getPackage().getName());
        return factory;
    }

    @Bean
    static JpaTransactionManager transactionManager(EntityManagerFactory factory) {
        return new JpaTransactionManager(factory);
    }

    @Override
    <T> T inSession(String tenant, Function<TradeSession, T> work) {
        return repositories.withRepository(JpaGoodsSpuRepositoryImpl.class, tenant, goods ->
                repositories.withRepository(JpaTradeOrderRepositoryImpl.class, tenant, orders ->
                        CatalogDatabase.inSession(goods, orders, work)));
    }
}
