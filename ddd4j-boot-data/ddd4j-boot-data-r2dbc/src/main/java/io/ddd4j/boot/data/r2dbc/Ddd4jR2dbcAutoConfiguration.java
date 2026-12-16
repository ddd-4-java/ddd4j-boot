package io.ddd4j.boot.data.r2dbc;

import io.ddd4j.data.r2dbc.transaction.R2dbcTransactions;
import io.r2dbc.spi.ConnectionFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;

/**
 * 将唯一可选的连接工厂交给上游独立事务执行器。业务操作使用回调中的连接，
 * 不会加入 Spring 的 TransactionalOperator 事务。
 */
@AutoConfiguration(afterName = "org.springframework.boot.r2dbc.autoconfigure.R2dbcAutoConfiguration")
@ConditionalOnClass({ConnectionFactory.class, R2dbcTransactions.class})
@ConditionalOnSingleCandidate(ConnectionFactory.class)
@ConditionalOnProperty(prefix = "ddd4j.data.r2dbc", name = "enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jR2dbcAutoConfiguration {

    /**
     * 供 Spring 在装配条件成立时创建 R2DBC 事务配置。
     */
    public Ddd4jR2dbcAutoConfiguration() {
    }

    /**
     * 为每次订阅提供独立的响应式事务。
     *
     * @param connectionFactory 宿主提供的连接工厂
     * @return 底座的事务执行器
     */
    @Bean
    @ConditionalOnMissingBean
    public R2dbcTransactions r2dbcTransactions(ConnectionFactory connectionFactory) {
        return new R2dbcTransactions(connectionFactory);
    }
}
