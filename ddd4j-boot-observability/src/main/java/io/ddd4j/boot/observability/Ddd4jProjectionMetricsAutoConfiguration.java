package io.ddd4j.boot.observability;

import io.ddd4j.core.cqrs.readmodel.ProjectionMetrics;
import io.ddd4j.metrics.OpenTelemetryProjectionMetrics;
import io.ddd4j.spring.projection.MicrometerProjectionMetrics;
import io.micrometer.core.instrument.MeterRegistry;
import io.opentelemetry.api.OpenTelemetry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 以应用已有的指标后端记录投影结果。与追踪开关独立，不启动导出器。
 */
@AutoConfiguration(beforeName = "io.ddd4j.boot.core.Ddd4jProjectionAutoConfiguration",
        afterName = {
                "org.springframework.boot.micrometer.metrics.autoconfigure.CompositeMeterRegistryAutoConfiguration",
                "org.springframework.boot.micrometer.metrics.autoconfigure.export.simple.SimpleMetricsExportAutoConfiguration",
                "org.springframework.boot.opentelemetry.autoconfigure.OpenTelemetrySdkAutoConfiguration"})
@ConditionalOnClass(ProjectionMetrics.class)
@ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jProjectionMetricsAutoConfiguration {

    /**
     * 创建投影指标配置，供 Spring 按现有指标后端选择相应的适配器。
     */
    public Ddd4jProjectionMetricsAutoConfiguration() {
    }

    private static final String PREFIX = "ddd4j.observability.projection";

    /** 隔离可选的 Spring Runtime 和 Micrometer 类型。 */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({MeterRegistry.class, MicrometerProjectionMetrics.class})
    @ConditionalOnProperty(prefix = PREFIX, name = "enabled", havingValue = "true")
    static class MicrometerConfiguration {

        @Bean
        @ConditionalOnMissingBean(ProjectionMetrics.class)
        @ConditionalOnSingleCandidate(MeterRegistry.class)
        @ConditionalOnProperty(prefix = PREFIX, name = "provider", havingValue = "micrometer", matchIfMissing = true)
        ProjectionMetrics micrometerProjectionMetrics(MeterRegistry registry) {
            return new MicrometerProjectionMetrics(registry);
        }
    }

    /** 显式选择 OpenTelemetry 时只使用应用提供的实例。 */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass({OpenTelemetry.class, OpenTelemetryProjectionMetrics.class})
    @ConditionalOnProperty(prefix = PREFIX, name = "enabled", havingValue = "true")
    static class OpenTelemetryConfiguration {

        @Bean
        @ConditionalOnMissingBean(ProjectionMetrics.class)
        @ConditionalOnSingleCandidate(OpenTelemetry.class)
        @ConditionalOnProperty(prefix = PREFIX, name = "provider", havingValue = "otel")
        ProjectionMetrics openTelemetryProjectionMetrics(OpenTelemetry openTelemetry) {
            return new OpenTelemetryProjectionMetrics(openTelemetry, "io.ddd4j.projection");
        }
    }
}
