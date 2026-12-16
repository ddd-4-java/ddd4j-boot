package io.ddd4j.boot.sample.catalog;

import io.ddd4j.data.mybatis.config.Ddd4jMybatisConfigurer;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase;
import io.ddd4j.boot.sample.trade.infrastructure.mybatis.mapper.GoodsSkuMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatis.mapper.GoodsSpuMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatis.mapper.TradeOrderItemMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatis.mapper.TradeOrderMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatis.repository.impl.MybatisGoodsSpuRepositoryImpl;
import io.ddd4j.boot.sample.trade.infrastructure.mybatis.repository.impl.MybatisTradeOrderRepositoryImpl;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.function.Function;

/** 仅加载当前适配器的 Mapper。代理由 SqlSessionTemplate 绑定到当前 Spring 事务。 */
@ConditionalOnProperty(name = "catalog.persistence", havingValue = "mybatis", matchIfMissing = true)
class MybatisCatalogTransactions extends SpringCatalogTransactions {
    private final SqlSessionTemplate sql;

    MybatisCatalogTransactions(TransactionTemplate transactions, SqlSessionTemplate sql) {
        super(transactions);
        this.sql = sql;
    }

    @Bean
    static SqlSessionTemplate sqlSessionTemplate(DataSource source) {
        Configuration config = new Configuration();
        config.setEnvironment(new Environment("catalog", new SpringManagedTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.addInterceptor(new Ddd4jMybatisConfigurer().build());
        config.addMapper(GoodsSpuMapper.class);
        config.addMapper(GoodsSkuMapper.class);
        config.addMapper(TradeOrderMapper.class);
        config.addMapper(TradeOrderItemMapper.class);
        return new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(config));
    }

    @Override
    <T> T inSession(String tenant, Function<TradeSession, T> work) {
        return CatalogDatabase.inSession(
                new MybatisGoodsSpuRepositoryImpl(sql.getMapper(GoodsSpuMapper.class),
                        sql.getMapper(GoodsSkuMapper.class), tenant),
                new MybatisTradeOrderRepositoryImpl(sql.getMapper(TradeOrderMapper.class),
                        sql.getMapper(TradeOrderItemMapper.class), tenant), work);
    }
}
