package io.ddd4j.boot.sample.catalog;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import io.ddd4j.data.mybatisplus.config.Ddd4jMybatisConfigurer;
import io.ddd4j.data.mybatisplus.plugins.handler.AuditMetaObjectHandler;
import io.ddd4j.boot.sample.trade.domain.trade.repository.TradeSession;
import io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.mapper.GoodsSkuMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.mapper.GoodsSpuMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.mapper.TradeOrderItemMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.mapper.TradeOrderMapper;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.repository.impl.MybatisPlusGoodsSpuRepositoryImpl;
import io.ddd4j.boot.sample.trade.infrastructure.mybatisplus.repository.impl.MybatisPlusTradeOrderRepositoryImpl;
import org.apache.ibatis.mapping.Environment;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.util.function.Function;

/** 仅加载当前适配器的 Mapper。代理由 SqlSessionTemplate 绑定到当前 Spring 事务。 */
@ConditionalOnProperty(name = "catalog.persistence", havingValue = "mybatisplus")
class MybatisPlusCatalogTransactions extends SpringCatalogTransactions {
    private final SqlSessionTemplate sql;

    MybatisPlusCatalogTransactions(TransactionTemplate transactions, SqlSessionTemplate sql) {
        super(transactions);
        this.sql = sql;
    }

    @Bean
    static SqlSessionTemplate sqlSessionTemplate(DataSource source) {
        MybatisConfiguration config = new MybatisConfiguration();
        config.setEnvironment(new Environment("catalog", new SpringManagedTransactionFactory(), source));
        config.setMapUnderscoreToCamelCase(true);
        config.addInterceptor(new Ddd4jMybatisConfigurer().tenant("tenant_id", table -> false).build());
        GlobalConfigUtils.getGlobalConfig(config).setMetaObjectHandler(new AuditMetaObjectHandler());
        config.addMapper(GoodsSpuMapper.class);
        config.addMapper(GoodsSkuMapper.class);
        config.addMapper(TradeOrderMapper.class);
        config.addMapper(TradeOrderItemMapper.class);
        return new SqlSessionTemplate(new MybatisSqlSessionFactoryBuilder().build(config));
    }

    @Override
    <T> T inSession(String tenant, Function<TradeSession, T> work) {
        return CatalogDatabase.inSession(
                new MybatisPlusGoodsSpuRepositoryImpl(sql.getMapper(GoodsSpuMapper.class),
                        sql.getMapper(GoodsSkuMapper.class), tenant),
                new MybatisPlusTradeOrderRepositoryImpl(sql.getMapper(TradeOrderMapper.class),
                        sql.getMapper(TradeOrderItemMapper.class), tenant), work);
    }
}
