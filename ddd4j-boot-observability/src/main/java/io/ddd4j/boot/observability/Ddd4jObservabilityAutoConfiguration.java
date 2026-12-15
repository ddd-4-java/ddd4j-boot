package io.ddd4j.boot.observability;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ClientHttpRequestInterceptor;

/**
 * Java 8 维护线只装配 MDC、TTL 上下文桥和出站 W3C 请求头拦截器。
 * 追踪默认关闭，不创建采样器或远端导出器。
 */
@AutoConfiguration
@ConditionalOnClass(ClientHttpRequestInterceptor.class)
@ConditionalOnProperty(name = "ddd4j.enabled", havingValue = "true", matchIfMissing = true)
public class Ddd4jObservabilityAutoConfiguration {

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnProperty(name = "ddd4j.observability.tracing.enabled", havingValue = "true")
    static class TracingConfiguration {

        @Bean
        @ConditionalOnMissingBean
        TraceContextBridge traceContextBridge() {
            return new MdcTtlTraceContextBridge();
        }

        @Bean
        @ConditionalOnMissingBean
        TraceparentRestTemplateInterceptor traceparentRestTemplateInterceptor(TraceContextBridge bridge) {
            return new TraceparentRestTemplateInterceptor(bridge);
        }
    }
}
