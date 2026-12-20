package io.ddd4j.boot.sample;

import com.sun.net.httpserver.HttpServer;
import io.opentelemetry.exporter.otlp.http.metrics.OtlpHttpMetricExporter;
import io.opentelemetry.exporter.prometheus.PrometheusHttpServer;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.logs.SdkLoggerProvider;
import io.opentelemetry.sdk.metrics.SdkMeterProvider;
import io.opentelemetry.sdk.metrics.export.PeriodicMetricReader;
import org.junit.jupiter.api.Test;
import org.springframework.util.StreamUtils;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URI;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** 使用示例自身的运行依赖验证 SDK 和 RocketMQ 传递引入的导出器。 */
class RocketMqTelemetryCompatibilityTest {

    @Test
    void initializesLogProvider() {
        try (SdkLoggerProvider logs = SdkLoggerProvider.builder().build()) {
            logs.get("rocketmq").logRecordBuilder().setBody("probe").emit();
            assertTrue(logs.forceFlush().join(5, TimeUnit.SECONDS).isSuccess());
        }
    }

    @Test
    void deliversOtlpMetricToLoopback() throws Exception {
        AtomicBoolean received = new AtomicBoolean();
        HttpServer receiver = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        receiver.createContext("/v1/metrics", exchange -> {
            try {
                String body = StreamUtils.copyToString(exchange.getRequestBody(), StandardCharsets.ISO_8859_1);
                if ("POST".equals(exchange.getRequestMethod()) && body.contains("rocketmq_probe")) {
                    received.set(true);
                }
                exchange.getResponseHeaders().set("Content-Type", "application/x-protobuf");
                exchange.sendResponseHeaders(200, -1);
            } finally {
                exchange.close();
            }
        });
        receiver.start();
        try {
            String endpoint = "http://127.0.0.1:" + receiver.getAddress().getPort() + "/v1/metrics";
            OtlpHttpMetricExporter exporter = OtlpHttpMetricExporter.builder().setEndpoint(endpoint).build();
            try (SdkMeterProvider meters = SdkMeterProvider.builder()
                    .registerMetricReader(PeriodicMetricReader.builder(exporter).build()).build()) {
                meters.get("rocketmq").counterBuilder("rocketmq_probe").build().add(1);
                assertTrue(meters.forceFlush().join(5, TimeUnit.SECONDS).isSuccess());
                // 传输层链接失败时，forceFlush 也可能成功。必须验证接收端拿到了本次计数器。
                assertTrue(received.get());
            }
        } finally {
            receiver.stop(0);
        }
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
