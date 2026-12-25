package io.ddd4j.boot.data.r2dbc;

import io.ddd4j.data.r2dbc.transaction.R2dbcTransactions;
import io.r2dbc.spi.Connection;
import io.r2dbc.spi.ConnectionFactory;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Ddd4jR2dbcAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jR2dbcAutoConfiguration.class));

    @Test
    void requiresOneFactoryAndRespectsExplicitChoices() {
        runner.run(context -> assertThat(context).doesNotHaveBean(R2dbcTransactions.class));
        ConnectionFactory factory = mock(ConnectionFactory.class);
        ApplicationContextRunner configured = runner.withBean("one", ConnectionFactory.class, () -> factory);
        configured.withBean("two", ConnectionFactory.class, () -> mock(ConnectionFactory.class))
                .run(context -> assertThat(context).doesNotHaveBean(R2dbcTransactions.class));
        configured.withPropertyValues("ddd4j.data.r2dbc.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(R2dbcTransactions.class));
        R2dbcTransactions custom = new R2dbcTransactions(factory);
        configured.withBean(R2dbcTransactions.class, () -> custom).run(context ->
                assertThat(context.getBean(R2dbcTransactions.class)).isSameAs(custom));
    }

    @Test
    void releasesConnectionAfterCommit() {
        Connection connection = connection();
        configured(connection).run(context -> {
            R2dbcTransactions transactions = context.getBean(R2dbcTransactions.class);
            assertThat(transactions.execute(Mono::just).block()).isSameAs(connection);
            InOrder order = inOrder(connection);
            order.verify(connection).beginTransaction();
            order.verify(connection).commitTransaction();
            order.verify(connection).setAutoCommit(true);
            order.verify(connection).close();
        });
    }

    @Test
    void rollsBackOnErrorAndOnCancellation() {
        for (boolean cancel : new boolean[]{false, true}) {
            Connection connection = connection();
            configured(connection).run(context -> {
                R2dbcTransactions transactions = context.getBean(R2dbcTransactions.class);
                if (cancel) {
                    transactions.execute(c -> Mono.never()).subscribe().dispose();
                } else {
                    Throwable cause = new IllegalStateException("订单无效");
                    assertThatThrownBy(() -> transactions.execute(c -> Mono.error(cause)).block()).isSameAs(cause);
                }
                verify(connection, never()).commitTransaction();
                InOrder order = inOrder(connection);
                order.verify(connection).rollbackTransaction();
                order.verify(connection).close();
            });
        }
    }

    private ApplicationContextRunner configured(Connection connection) {
        ConnectionFactory factory = mock(ConnectionFactory.class);
        doReturn(Mono.just(connection)).when(factory).create();
        return runner.withBean(ConnectionFactory.class, () -> factory);
    }

    private Connection connection() {
        Connection connection = mock(Connection.class);
        when(connection.isAutoCommit()).thenReturn(true);
        when(connection.setAutoCommit(false)).thenReturn(Mono.empty());
        when(connection.setAutoCommit(true)).thenReturn(Mono.empty());
        when(connection.beginTransaction()).thenReturn(Mono.empty());
        when(connection.commitTransaction()).thenReturn(Mono.empty());
        when(connection.rollbackTransaction()).thenReturn(Mono.empty());
        when(connection.close()).thenReturn(Mono.empty());
        return connection;
    }
}
