package io.ddd4j.boot.catchlog;

import io.ddd4j.annotation.invocation.CatchAndLog;
import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.BizRuntimeException;
import io.ddd4j.core.invocation.InvocationExceptionTranslator;
import io.ddd4j.core.invocation.InvocationResponseHandler;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.jdbc.datasource.DataSourceUtils;
import reactor.core.publisher.Mono;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;

class CatchLogAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(CatchLogAutoConfiguration.class))
            .withBean(Orders.class).withBean(Queries.class);

    @Test
    void interceptsOnceWithoutCola() {
        assertThatThrownBy(() -> Class.forName("com.alibaba.cola.dto.Response"))
                .isInstanceOf(ClassNotFoundException.class);
        runner.run(context -> {
            Orders orders = context.getBean(Orders.class);
            assertThat(AopUtils.isAopProxy(orders)).isTrue();
            assertThat(orders.success().getData()).isEqualTo("ok");
            R<?> result = orders.reject();
            assertThat(result.getCode()).isEqualTo(41001);
            assertThat(result.getMsg()).isEqualTo("订单不存在");
            assertThat(orders.count()).isEqualTo(1);
            assertThat(orders.system().getCode()).isEqualTo(500);
            assertThat(orders.system().getMsg()).doesNotContain("secret");
            assertThatThrownBy(orders::forbidden).isInstanceOf(SecurityException.class);
            assertThatThrownBy(orders::unsupported).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> orders.stream().block()).isInstanceOf(BizRuntimeException.class);
            Queries queries = context.getBean(Queries.class);
            assertThat(queries.annotated().isOk()).isFalse();
            assertThatThrownBy(queries::plain).isInstanceOf(BizRuntimeException.class);
        });
    }

    @Test
    void disabledAndCustomHandlers() {
        runner.withPropertyValues("ddd4j.catchlog.enabled=false").run(context -> {
            assertThat(context).doesNotHaveBean(CatchLogAspect.class);
            assertThatThrownBy(context.getBean(Orders.class)::reject).isInstanceOf(BizRuntimeException.class);
        });
        runner.withBean(InvocationResponseHandler.class, () -> (type, failure) -> R.fail("custom"))
                .run(context -> assertThat(context.getBean(Orders.class).reject().getMsg()).isEqualTo("custom"));
        runner.withBean(InvocationExceptionTranslator.class, () -> cause -> Optional.empty())
                .run(context -> assertThatThrownBy(context.getBean(Orders.class)::reject)
                        .isInstanceOf(BizRuntimeException.class));
    }

    @Test
    void rollsBackBeforeMapping() {
        runner.withUserConfiguration(Database.class).run(context -> {
            DataSource source = context.getBean(DataSource.class);
            try (Connection con = source.getConnection(); Statement sql = con.createStatement()) {
                sql.execute("create table orders(id int primary key)");
                assertThat(context.getBean(Writer.class).insert().getCode()).isEqualTo(41001);
                try (ResultSet rows = sql.executeQuery("select count(*) from orders")) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getInt(1)).isZero();
                }
            }
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    static class Database {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource("jdbc:h2:mem:catchlog");
        }

        @Bean
        DataSourceTransactionManager transactionManager(DataSource source) {
            return new DataSourceTransactionManager(source);
        }

        @Bean
        Writer writer(DataSource source) {
            return new Writer(source);
        }
    }

    @CatchAndLog
    static class Writer {
        private final DataSource source;
        Writer(DataSource source) {
            this.source = source;
        }

        @Transactional
        public R<?> insert() throws SQLException {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isTrue();
            Connection con = DataSourceUtils.getConnection(source);
            try (Statement sql = con.createStatement()) {
                sql.executeUpdate("insert into orders values (1)");
                throw new BizRuntimeException(41001, "rollback");
            } finally {
                DataSourceUtils.releaseConnection(con, source);
            }
        }
    }

    @CatchAndLog
    static class Orders {
        private int calls;
        public R<String> success() { return R.ok("ok"); }
        public int count() { return calls; }
        @CatchAndLog
        public R<?> reject() {
            calls++;
            throw new BizRuntimeException(41001, "订单不存在");
        }
        public R<?> system() { throw new IllegalStateException("secret"); }
        public R<?> forbidden() { throw new SecurityException(); }
        public String unsupported() { throw new IllegalArgumentException(); }
        public Mono<R<?>> stream() { return Mono.error(new BizRuntimeException("async")); }
    }

    static class Queries {
        @CatchAndLog
        public R<?> annotated() { return plain(); }
        public R<?> plain() { throw new BizRuntimeException("rejected"); }
    }
}
