package io.ddd4j.boot.mq.rocketmq;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.logging.org.slf4j.LoggerFactory;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** 验证 RocketMQ 客户端的日志、参数和异常进入宿主日志系统。 */
@Slf4j
class RocketMQLoggingTest {

    @Test
    void clientShouldUseApplicationLoggingWithoutEmbeddedReceiver() {
        ListAppender<ILoggingEvent> events = new ListAppender<>();
        events.start();
        ((Logger) log).addAppender(events);
        try {
            LoggerFactory.getILoggerFactory().getLogger(log.getName()).warn("retry {}", 3);
            LoggerFactory.getILoggerFactory().getLogger(log.getName())
                    .error("send failed", new IllegalStateException("broker unavailable"));
            assertThat(events.list).hasSize(2);
            assertThat(events.list.get(0).getLevel()).isEqualTo(Level.WARN);
            assertThat(events.list.get(0).getFormattedMessage()).isEqualTo("retry 3");
            assertThat(events.list.get(1).getLevel()).isEqualTo(Level.ERROR);
            assertThat(events.list.get(1).getThrowableProxy().getMessage()).isEqualTo("broker unavailable");
            assertThat(getClass().getResource(
                    "/org/apache/rocketmq/logging/ch/qos/logback/classic/net/SocketReceiver.class")).isNull();
        } finally {
            ((Logger) log).detachAppender(events);
            events.stop();
        }
    }
}
