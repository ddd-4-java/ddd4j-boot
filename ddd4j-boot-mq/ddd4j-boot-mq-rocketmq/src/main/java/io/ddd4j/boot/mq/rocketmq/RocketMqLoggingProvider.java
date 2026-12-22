package io.ddd4j.boot.mq.rocketmq;

import org.apache.rocketmq.logging.org.slf4j.ILoggerFactory;
import org.apache.rocketmq.logging.org.slf4j.IMarkerFactory;
import org.apache.rocketmq.logging.org.slf4j.Marker;
import org.apache.rocketmq.logging.org.slf4j.event.Level;
import org.apache.rocketmq.logging.org.slf4j.helpers.AbstractLogger;
import org.apache.rocketmq.logging.org.slf4j.helpers.BasicMDCAdapter;
import org.apache.rocketmq.logging.org.slf4j.helpers.BasicMarkerFactory;
import org.apache.rocketmq.logging.org.slf4j.helpers.LegacyAbstractLogger;
import org.apache.rocketmq.logging.org.slf4j.spi.MDCAdapter;
import org.apache.rocketmq.logging.org.slf4j.spi.SLF4JServiceProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.slf4j.MarkerFactory;
import org.slf4j.helpers.MessageFormatter;
import org.slf4j.spi.LocationAwareLogger;

import java.util.Map;
import java.util.Objects;

/**
 * 将 RocketMQ 重定位后的 SLF4J 2 日志交给 Boot 2 应用的 SLF4J 1.7 后端。
 * 通过服务发现加载，不依赖 Spring 上下文，也不启动第二个日志后端。
 */
public final class RocketMqLoggingProvider implements SLF4JServiceProvider {

    private final ILoggerFactory loggers = ClientLogger::new;
    private final IMarkerFactory markers = new BasicMarkerFactory();
    private final MDCAdapter context = new ApplicationContextMap();

    @Override
    public void initialize() {
        // 所有适配器在构造时就绪，宿主日志系统由应用自行初始化。
    }

    @Override
    public ILoggerFactory getLoggerFactory() {
        return loggers;
    }

    @Override
    public IMarkerFactory getMarkerFactory() {
        return markers;
    }

    @Override
    public MDCAdapter getMDCAdapter() {
        return context;
    }

    @Override
    public String getRequestedApiVersion() {
        return "2.0.99";
    }

    /** SLF4J 1.7 没有按键维护栈的接口，栈操作由 RocketMQ 的基础实现管理。 */
    private static final class ApplicationContextMap extends BasicMDCAdapter {

        @Override
        public void put(String key, String value) {
            MDC.put(key, value);
        }

        @Override
        public String get(String key) {
            return MDC.get(key);
        }

        @Override
        public void remove(String key) {
            MDC.remove(key);
        }

        @Override
        public void clear() {
            MDC.clear();
        }

        @Override
        public Map<String, String> getCopyOfContextMap() {
            return MDC.getCopyOfContextMap();
        }

        @Override
        public void setContextMap(Map<String, String> values) {
            if (Objects.isNull(values)) {
                MDC.clear();
            } else {
                MDC.setContextMap(values);
            }
        }
    }

    /** 动态保留客户端的日志名称和宿主级别，交由 SLF4J 解析多种参数重载。 */
    private static final class ClientLogger extends LegacyAbstractLogger {

        private static final long serialVersionUID = 1L;

        private ClientLogger(String category) {
            this.name = category;
        }

        private Logger target() {
            return LoggerFactory.getILoggerFactory().getLogger(name);
        }

        @Override
        public boolean isTraceEnabled() {
            return target().isTraceEnabled();
        }

        @Override
        public boolean isDebugEnabled() {
            return target().isDebugEnabled();
        }

        @Override
        public boolean isInfoEnabled() {
            return target().isInfoEnabled();
        }

        @Override
        public boolean isWarnEnabled() {
            return target().isWarnEnabled();
        }

        @Override
        public boolean isErrorEnabled() {
            return target().isErrorEnabled();
        }

        @Override
        protected String getFullyQualifiedCallerName() {
            return AbstractLogger.class.getName();
        }

        @Override
        protected void handleNormalizedLoggingCall(Level level, Marker marker, String pattern,
                                                   Object[] arguments, Throwable cause) {
            org.slf4j.Marker tag = Objects.isNull(marker) ? null : MarkerFactory.getMarker(marker.getName());
            if (target() instanceof LocationAwareLogger) {
                ((LocationAwareLogger) target()).log(tag, getFullyQualifiedCallerName(), level.toInt(),
                        pattern, arguments, cause);
                return;
            }
            String message = MessageFormatter.arrayFormat(pattern, arguments, cause).getMessage();
            switch (level) {
                case TRACE:
                    target().trace(tag, message, cause);
                    break;
                case DEBUG:
                    target().debug(tag, message, cause);
                    break;
                case INFO:
                    target().info(tag, message, cause);
                    break;
                case WARN:
                    target().warn(tag, message, cause);
                    break;
                case ERROR:
                    target().error(tag, message, cause);
                    break;
                default:
                    throw new IllegalArgumentException("Unsupported RocketMQ log level " + level);
            }
        }
    }
}
