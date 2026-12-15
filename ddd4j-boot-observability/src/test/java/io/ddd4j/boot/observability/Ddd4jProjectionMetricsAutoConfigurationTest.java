package io.ddd4j.boot.observability;

import io.ddd4j.core.constant.ProjectionConstants;
import io.ddd4j.core.cqrs.readmodel.ProjectionMetrics;
import io.ddd4j.metrics.OpenTelemetryProjectionMetrics;
import io.ddd4j.spring.projection.MicrometerProjectionMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.opentelemetry.api.OpenTelemetry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.autoconfigure.opentelemetry.OpenTelemetryAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** 校验投影指标的显式启用、单一后端选择及运行时回调。 */
class Ddd4jProjectionMetricsAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jProjectionMetricsAutoConfiguration.class));

    private final ApplicationContextRunner enabled =
            runner.withPropertyValues("ddd4j.observability.projection.enabled=true");

    @Test
    void backsOffByDefaultAndWhenGloballyDisabled() {
        runner.withBean(SimpleMeterRegistry.class).run(context ->
                assertThat(context).doesNotHaveBean(ProjectionMetrics.class));
        enabled.withBean(SimpleMeterRegistry.class).withPropertyValues("ddd4j.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(ProjectionMetrics.class));
    }

    @Test
    void doesNotCreateAnExporterOrSubstituteTheWrongProvider() {
        enabled.run(context -> assertThat(context).doesNotHaveBean(ProjectionMetrics.class));
        enabled.withBean(SimpleMeterRegistry.class).withPropertyValues("ddd4j.observability.projection.provider=otel")
                .run(context -> assertThat(context).doesNotHaveBean(ProjectionMetrics.class));
        enabled.withBean(SimpleMeterRegistry.class)
                .withClassLoader(new FilteredClassLoader(MicrometerProjectionMetrics.class))
                .run(context -> assertThat(context).doesNotHaveBean(ProjectionMetrics.class));
    }

    @Test
    void applicationMetricsTakePrecedence() {
        ProjectionMetrics custom = mock(ProjectionMetrics.class);
        enabled.withBean(SimpleMeterRegistry.class).withBean(ProjectionMetrics.class, () -> custom)
                .run(context -> assertThat(context.getBean(ProjectionMetrics.class)).isSameAs(custom));
    }

    @Test
    void micrometerRecordsCommittedEventCountTimeAndFailurePerStream() {
        enabled.withBean(SimpleMeterRegistry.class).withBean(OpenTelemetry.class, OpenTelemetry::noop)
                .run(context -> {
                    ProjectionMetrics metrics = context.getBean(ProjectionMetrics.class);
                    assertThat(metrics).isInstanceOf(MicrometerProjectionMetrics.class);
                    metrics.onRunCompleted("orders", 4, 2_000_000L, 37L);
                    metrics.onRunFailed("shipments", new IllegalStateException("test"));
                    MeterRegistry registry = context.getBean(MeterRegistry.class);
                    assertThat(registry.get(ProjectionConstants.METRIC_EVENTS_TOTAL)
                            .tag(ProjectionConstants.TAG_STREAM, "orders").counter().count()).isEqualTo(4);
                    assertThat(registry.get(ProjectionConstants.METRIC_RUN_DURATION)
                            .tag(ProjectionConstants.TAG_STREAM, "orders").timer()
                            .totalTime(TimeUnit.MILLISECONDS)).isEqualTo(2);
                    assertThat(registry.get(ProjectionConstants.METRIC_ERRORS_TOTAL)
                            .tag(ProjectionConstants.TAG_STREAM, "shipments").counter().count()).isEqualTo(1);
                    assertThat(registry.find(ProjectionConstants.METRIC_EVENTS_TOTAL)
                            .tag(ProjectionConstants.TAG_STREAM, "shipments").counter()).isNull();
                });
    }

    @Test
    void selectsOpenTelemetryEvenWithoutMicrometer() {
        enabled.withPropertyValues("ddd4j.observability.projection.provider=otel")
                .withClassLoader(new FilteredClassLoader(MeterRegistry.class))
                .withBean(OpenTelemetry.class, OpenTelemetry::noop)
                .run(context -> {
                    assertThat(context).hasSingleBean(ProjectionMetrics.class);
                    ProjectionMetrics metrics = context.getBean(ProjectionMetrics.class);
                    assertThat(metrics).isInstanceOf(OpenTelemetryProjectionMetrics.class);
                    metrics.onRunStarted("orders");
                    metrics.onRunCompleted("orders", 1, 1_000L, 1L);
                    metrics.onRunFailed("orders", new IllegalArgumentException("test"));
                });
    }

    @Test
    void usesBootManagedOpenTelemetrySdk() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(Ddd4jProjectionMetricsAutoConfiguration.class,
                        OpenTelemetryAutoConfiguration.class))
                .withPropertyValues("ddd4j.observability.projection.enabled=true",
                        "ddd4j.observability.projection.provider=otel")
                .run(context -> {
                    assertThat(context).hasSingleBean(OpenTelemetry.class);
                    assertThat(context).hasSingleBean(ProjectionMetrics.class);
                    assertThat(context.getBean(ProjectionMetrics.class))
                            .isInstanceOf(OpenTelemetryProjectionMetrics.class);
                });
    }

    @Test
    void registeredThroughBootImports() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(Ddd4jProjectionMetricsAutoConfiguration.class.getName());
    }
}
