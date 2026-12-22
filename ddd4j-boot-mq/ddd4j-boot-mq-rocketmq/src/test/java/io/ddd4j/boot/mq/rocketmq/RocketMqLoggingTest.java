package io.ddd4j.boot.mq.rocketmq;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.apache.rocketmq.logging.org.slf4j.Logger;
import org.apache.rocketmq.logging.org.slf4j.LoggerFactory;
import org.apache.rocketmq.logging.org.slf4j.MDC;
import org.apache.rocketmq.logging.org.slf4j.MarkerFactory;
import org.apache.rocketmq.logging.org.slf4j.spi.SLF4JServiceProvider;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Objects;
import java.util.ServiceLoader;

import static org.assertj.core.api.Assertions.assertThat;

/** 在 RocketMQ 真实日志 API 和宿主 Logback 之间验证服务发现、上下文和事件。 */
class RocketMqLoggingTest {

    @Test
    void loadsOnlyTheApplicationBridge() {
        ServiceLoader<SLF4JServiceProvider> services = ServiceLoader.load(
                SLF4JServiceProvider.class, LoggerFactory.class.getClassLoader());
        assertThat(services).extracting(service -> service.getClass().getName())
                .containsExactly("io.ddd4j.boot.mq.rocketmq.RocketMqLoggingProvider");
        assertThat(LoggerFactory.class.getResource(
                "/org/apache/rocketmq/logging/ch/qos/logback/classic/Logger.class")).isNull();
    }

    private static final String CATEGORY = "RocketmqClient.bridgeTest";

    private Logger client() {
        return LoggerFactory.getILoggerFactory().getLogger(CATEGORY);
    }

    @Test
    void routesFormattedEventsAndExceptionsToApplicationLogger() {
        verifyOutput((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getILoggerFactory().getLogger(CATEGORY));
    }

    private void verifyOutput(ch.qos.logback.classic.Logger host) {
        ListAppender<ILoggingEvent> output = new ListAppender<>();
        Level previous = host.getLevel();
        boolean additive = host.isAdditive();
        output.start();
        host.addAppender(output);
        try {
            host.setAdditive(false);
            host.setLevel(Level.INFO);
            assertThat(client().isDebugEnabled()).isFalse();
            client().debug("filtered");
            client().info("message {}", 17);
            client().warn(MarkerFactory.getMarker("orders"), "retry {}", 3);
            client().error("publish {}", "failed", new IllegalStateException("broker unavailable"));
            assertThat(output.list).extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("message 17", "retry 3", "publish failed");
            assertThat(output.list.get(1).getMarker().getName()).isEqualTo("orders");
            assertThat(output.list.get(2).getThrowableProxy().getMessage()).isEqualTo("broker unavailable");
            host.setLevel(Level.TRACE);
            client().trace("trace");
            client().debug("debug");
            client().atInfo().addArgument(42).log("order {}");
            assertThat(output.list.get(5).getFormattedMessage()).isEqualTo("order 42");
            assertThat(output.list).extracting(ILoggingEvent::getLevel)
                    .containsExactly(Level.INFO, Level.WARN, Level.ERROR, Level.TRACE, Level.DEBUG, Level.INFO);
        } finally {
            host.setLevel(previous);
            host.setAdditive(additive);
            host.detachAppender(output);
            output.stop();
        }
    }

    @Test
    void sharesApplicationContextAndKeepsRocketMqStackOperations() {
        Map<String, String> previous = org.slf4j.MDC.getCopyOfContextMap();
        try {
            org.slf4j.MDC.put("id", "order-17");
            assertThat(MDC.get("id")).isEqualTo("order-17");
            MDC.put("topic", "orders");
            assertThat(org.slf4j.MDC.get("topic")).isEqualTo("orders");
            MDC.pushByKey("stack", "one");
            assertThat(MDC.popByKey("stack")).isEqualTo("one");
            MDC.remove("topic");
            assertThat(org.slf4j.MDC.get("topic")).isNull();
        } finally {
            MDC.getMDCAdapter().clearDequeByKey("stack");
            MDC.clear();
            if (Objects.nonNull(previous)) {
                org.slf4j.MDC.setContextMap(previous);
            }
        }
    }
}
