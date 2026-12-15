package io.ddd4j.boot.observability;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证 JDK 8 线只按开关装配已有追踪组件，并保留宿主自定义桥。 */
class Ddd4jObservabilityAutoConfigurationTest {

    private static final String TRACING = "ddd4j.observability.tracing.enabled=true";
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jObservabilityAutoConfiguration.class));

    @Test
    void shouldRemainInactiveByDefaultOrWhenGloballyDisabled() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(TraceContextBridge.class)
                .doesNotHaveBean(TraceparentRestTemplateInterceptor.class));
        runner.withPropertyValues(TRACING, "ddd4j.enabled=false").run(context ->
                assertThat(context).hasNotFailed().doesNotHaveBean(TraceContextBridge.class)
                        .doesNotHaveBean(TraceparentRestTemplateInterceptor.class));
    }

    @Test
    void shouldUseBridgeForOutgoingTraceparent() {
        runner.withPropertyValues(TRACING).run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(TraceContextBridge.class)
                    .hasSingleBean(TraceparentRestTemplateInterceptor.class);
            TraceContextBridge bridge = context.getBean(TraceContextBridge.class);
            String traceId = TraceparentCodec.generateTraceId();
            bridge.attach(traceId, "orders", "payment");
            try {
                MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("/orders"));
                context.getBean(TraceparentRestTemplateInterceptor.class)
                        .intercept(request, new byte[0], (outbound, body) ->
                                new MockClientHttpResponse(new byte[0], HttpStatus.OK));
                String header = request.getHeaders().getFirst(TraceLogFields.HEADER_TRACEPARENT);
                assertThat(TraceparentCodec.isValid(header)).isTrue();
                assertThat(TraceparentCodec.extractTraceId(header)).isEqualTo(traceId);
            } finally {
                bridge.detach();
            }
        });
    }

    @Test
    void shouldBackOffForCustomBeans() {
        TraceContextBridge bridge = new MdcTtlTraceContextBridge();
        TraceparentRestTemplateInterceptor interceptor = new TraceparentRestTemplateInterceptor(bridge);
        runner.withPropertyValues(TRACING).withBean(TraceContextBridge.class, () -> bridge)
                .withBean(TraceparentRestTemplateInterceptor.class, () -> interceptor)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(TraceContextBridge.class)).isSameAs(bridge);
                    assertThat(context.getBean(TraceparentRestTemplateInterceptor.class)).isSameAs(interceptor);
                });
    }
}
