package io.ddd4j.boot.qlexpress;

import io.ddd4j.extension.qlexpress.model.QLExpressExecutionOptions;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * QLExpress Boot 配置。
 */
@ConfigurationProperties(prefix = QLExpressProperties.PREFIX)
public class QLExpressProperties {

    /** 配置属性绑定前缀。 */
    public static final String PREFIX = "ddd4j.qlexpress";

    private boolean enabled = true;
    private boolean builtInFunctions = true;
    private boolean allowPrivateAccess;
    private boolean traceExpression;
    private long timeoutMillis = QLExpressExecutionOptions.DEFAULT_TIMEOUT_MILLIS;
    private boolean cache = true;
    private boolean precise;
    private boolean avoidNullPointer;
    private int maxArrayLength = QLExpressExecutionOptions.DEFAULT_MAX_ARRAY_LENGTH;
    private final Rules rules = new Rules();

    /** {@return 启用标志} */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置启用标志。
     * @param enabled 启用标志
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /** {@return 内置函数开关} */
    public boolean isBuiltInFunctions() {
        return builtInFunctions;
    }

    /**
     * 设置内置函数开关。
     * @param builtInFunctions 内置函数开关
     */
    public void setBuiltInFunctions(boolean builtInFunctions) {
        this.builtInFunctions = builtInFunctions;
    }

    /** {@return 对私有成员的访问许可} */
    public boolean isAllowPrivateAccess() {
        return allowPrivateAccess;
    }

    /**
     * 设置对私有成员的访问许可。
     * @param allowPrivateAccess 对私有成员的访问许可
     */
    public void setAllowPrivateAccess(boolean allowPrivateAccess) {
        this.allowPrivateAccess = allowPrivateAccess;
    }

    /** {@return 表达式执行跟踪开关} */
    public boolean isTraceExpression() {
        return traceExpression;
    }

    /**
     * 设置表达式执行跟踪开关。
     * @param traceExpression 表达式执行跟踪开关
     */
    public void setTraceExpression(boolean traceExpression) {
        this.traceExpression = traceExpression;
    }

    /** {@return 表达式执行超时（毫秒）} */
    public long getTimeoutMillis() {
        return timeoutMillis;
    }

    /**
     * 设置表达式执行超时（毫秒）。
     * @param timeoutMillis 表达式执行超时（毫秒）
     */
    public void setTimeoutMillis(long timeoutMillis) {
        this.timeoutMillis = timeoutMillis;
    }

    /** {@return 表达式缓存开关} */
    public boolean isCache() {
        return cache;
    }

    /**
     * 设置表达式缓存开关。
     * @param cache 表达式缓存开关
     */
    public void setCache(boolean cache) {
        this.cache = cache;
    }

    /** {@return 高精度运算开关} */
    public boolean isPrecise() {
        return precise;
    }

    /**
     * 设置高精度运算开关。
     * @param precise 高精度运算开关
     */
    public void setPrecise(boolean precise) {
        this.precise = precise;
    }

    /** {@return 空指针保护开关} */
    public boolean isAvoidNullPointer() {
        return avoidNullPointer;
    }

    /**
     * 设置空指针保护开关。
     * @param avoidNullPointer 空指针保护开关
     */
    public void setAvoidNullPointer(boolean avoidNullPointer) {
        this.avoidNullPointer = avoidNullPointer;
    }

    /** {@return 表达式可创建的最大数组长度} */
    public int getMaxArrayLength() {
        return maxArrayLength;
    }

    /**
     * 设置表达式可创建的最大数组长度。
     * @param maxArrayLength 表达式可创建的最大数组长度
     */
    public void setMaxArrayLength(int maxArrayLength) {
        this.maxArrayLength = maxArrayLength;
    }

    /** {@return 规则服务配置} */
    public Rules getRules() {
        return rules;
    }

    /** 规则管理与缓存设置。 */
    public static class Rules {
        private boolean enabled = true;
        private String cacheName = "ddd4j:qlexpress:rules";

        /** {@return 启用标志} */
        public boolean isEnabled() {
            return enabled;
        }

        /**
         * 设置启用标志。
         * @param enabled 启用标志
         */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        /** {@return 规则缓存名称} */
        public String getCacheName() {
            return cacheName;
        }

        /**
         * 设置规则缓存名称。
         * @param cacheName 规则缓存名称
         */
        public void setCacheName(String cacheName) {
            this.cacheName = cacheName;
        }
    }
}
