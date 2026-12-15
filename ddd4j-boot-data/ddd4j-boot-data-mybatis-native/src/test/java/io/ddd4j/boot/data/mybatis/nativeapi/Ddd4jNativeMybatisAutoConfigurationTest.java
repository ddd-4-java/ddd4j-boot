package io.ddd4j.boot.data.mybatis.nativeapi;

import io.ddd4j.data.mybatis.config.Ddd4jMybatisConfigurer;
import org.apache.ibatis.enhance.plugins.MybatisEnhanceInterceptor;
import org.apache.ibatis.enhance.plugins.inner.SqlObservationInnerInterceptor;
import org.apache.ibatis.enhance.plugins.inner.TenantLineInnerInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThat;

class Ddd4jNativeMybatisAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jNativeMybatisAutoConfiguration.class));

    @Test
    void onlyAppliesToConfiguredDataSources() {
        runner.run(context -> assertThat(context).doesNotHaveBean(MybatisEnhanceInterceptor.class));
        runner.withBean(DataSource.class, DriverManagerDataSource::new).run(context ->
                assertThat(context.getBean(MybatisEnhanceInterceptor.class).getInterceptors())
                        .extracting(Object::getClass).containsExactly(SqlObservationInnerInterceptor.class));
    }

    @Test
    void tenantIsOptInAndRunsBeforeObservation() {
        runner.withBean(DataSource.class, DriverManagerDataSource::new)
                .withBean(Ddd4jMybatisConfigurer.class, () ->
                        new Ddd4jMybatisConfigurer().tenant("tenant_id", table -> false))
                .run(context -> assertThat(context.getBean(MybatisEnhanceInterceptor.class).getInterceptors())
                        .extracting(Object::getClass)
                        .containsExactly(TenantLineInnerInterceptor.class, SqlObservationInnerInterceptor.class));
    }

    @Test
    void respectsDisabledAndUserProvidedPlugins() {
        ApplicationContextRunner source = runner.withBean(DataSource.class, DriverManagerDataSource::new);
        source.withPropertyValues("ddd4j.data.mybatis.enabled=false").run(context ->
                assertThat(context).doesNotHaveBean(MybatisEnhanceInterceptor.class));
        MybatisEnhanceInterceptor plugin = new MybatisEnhanceInterceptor();
        source.withBean(MybatisEnhanceInterceptor.class, () -> plugin).run(context ->
                assertThat(context.getBean(MybatisEnhanceInterceptor.class)).isSameAs(plugin));
    }
}
