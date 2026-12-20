package io.ddd4j.boot.sample;

import io.opentelemetry.exporter.otlp.http.metrics.OtlpHttpMetricExporter;
import io.opentelemetry.exporter.prometheus.PrometheusHttpServer;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 使用示例自身的运行依赖验证 SDK 和 RocketMQ 传递引入的导出器。 */
class RocketMqTelemetryCompatibilityTest {

    @Test
    void initializesLogProviderAndOtlpTransport() {
        try (SdkLoggerProvider logs = SdkLoggerProvider.builder().build()) {
            logs.get("rocketmq").logRecordBuilder().setBody("probe").emit();
            assertTrue(logs.forceFlush().join(5, TimeUnit.SECONDS).isSuccess());
        }
        OtlpHttpMetricExporter exporter = OtlpHttpMetricExporter.builder()
                .setEndpoint("http://127.0.0.1:1").build();
        assertTrue(exporter.shutdown().join(5, TimeUnit.SECONDS).isSuccess());
    }

    @Test
    void exportsCounterOnLoopback() throws Exception {
        try (PrometheusHttpServer reader = PrometheusHttpServer.builder().setHost("127.0.0.1").setPort(0).build();
             OpenTelemetrySdk sdk = OpenTelemetrySdk.builder().setMeterProvider(
                     SdkMeterProvider.builder().registerMetricReader(reader).build()).build()) {
            sdk.getMeter("rocketmq").counterBuilder("rocketmq_probe").build().add(1);
            // 导出器未公开动态端口。直接读取已绑定的地址，避免先占用再释放端口的竞态。
            Method address = reader.getClass().getDeclaredMethod("getAddress");
            address.setAccessible(true);
            int port = ((InetSocketAddress) address.invoke(reader)).getPort();
            URLConnection connection = new URI("http://127.0.0.1:" + port + "/metrics")
                    .toURL().openConnection(Proxy.NO_PROXY);
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(5000);
            try (BufferedReader input = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                assertTrue(input.lines().anyMatch(line -> line.matches("rocketmq_probe_total(\\{[^}]*})? 1([.]0)?")));
            }
        }
    }
}
