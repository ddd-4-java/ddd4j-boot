package io.ddd4j.boot.qrcode;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * QR code service and HTTP delivery settings.
 */
@ConfigurationProperties(prefix = QrCodeProperties.PREFIX)
public class QrCodeProperties {

    /** 配置属性绑定前缀。 */
    public static final String PREFIX = "ddd4j.qrcode";

    private boolean enabled = true;
    private int concurrency = Math.min(Runtime.getRuntime().availableProcessors(), 8);
    private int maxBatchSize = 100;
    private int maxUploadBytes = 10 * 1024 * 1024;
    private final Web web = new Web();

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

    /** {@return 允许并发执行的任务数} */
    public int getConcurrency() {
        return concurrency;
    }

    /**
     * 设置允许并发执行的任务数。
     * @param concurrency 允许并发执行的任务数
     */
    public void setConcurrency(int concurrency) {
        this.concurrency = concurrency;
    }

    /** {@return 每次请求允许的最大任务数} */
    public int getMaxBatchSize() {
        return maxBatchSize;
    }

    /**
     * 设置每次请求允许的最大任务数。
     * @param maxBatchSize 每次请求允许的最大任务数
     */
    public void setMaxBatchSize(int maxBatchSize) {
        this.maxBatchSize = maxBatchSize;
    }

    /** {@return 上传文件的大小上限（字节）} */
    public int getMaxUploadBytes() {
        return maxUploadBytes;
    }

    /**
     * 设置上传文件的大小上限（字节）。
     * @param maxUploadBytes 上传文件的大小上限（字节）
     */
    public void setMaxUploadBytes(int maxUploadBytes) {
        this.maxUploadBytes = maxUploadBytes;
    }

    /** {@return 二维码HTTP接口配置} */
    public Web getWeb() {
        return web;
    }

    /** 二维码接口开关。 */
    public static class Web {

        private boolean enabled;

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
    }
}