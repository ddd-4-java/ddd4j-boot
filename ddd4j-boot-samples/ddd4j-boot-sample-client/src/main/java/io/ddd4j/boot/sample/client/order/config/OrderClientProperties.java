package io.ddd4j.boot.sample.client.order.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * <p>通过 {@code order.service} 配置服务根地址、连接超时和读取超时。超时值均以毫秒计。</p>
 */
@ConfigurationProperties(prefix = "order.service")
public class OrderClientProperties {

    /** 客户端在该地址后追加 {@code /api/orders}，默认地址为 {@code http://localhost:8080}。 */
    private String baseUrl = "http://localhost:8080";
    /** 建立 HTTP 连接的最长等待时间，单位为毫秒，默认 5000。 */
    private int connectTimeout = 5000;
    /** 等待服务端响应数据的超时时间，单位为毫秒，默认 10000。 */
    private int readTimeout = 10000;

    /**
     * <p>读取订单服务根地址。</p>
     *
     * @return {@code String} 客户端在该地址后追加 {@code /api/orders}，默认地址为 {@code http://localhost:8080}
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * <p>设置订单服务根地址。</p>
     *
     * @param baseUrl {@code String} 客户端在该地址后追加 {@code /api/orders}，默认地址为 {@code http://localhost:8080}
     */
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /**
     * <p>读取连接超时时间。</p>
     *
     * @return {@code int} 建立 HTTP 连接的最长等待时间，单位为毫秒，默认 5000
     */
    public int getConnectTimeout() {
        return connectTimeout;
    }

    /**
     * <p>设置连接超时时间。</p>
     *
     * @param connectTimeout {@code int} 建立 HTTP 连接的最长等待时间，单位为毫秒，默认 5000
     */
    public void setConnectTimeout(int connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    /**
     * <p>读取读取超时时间。</p>
     *
     * @return {@code int} 等待服务端响应数据的超时时间，单位为毫秒，默认 10000
     */
    public int getReadTimeout() {
        return readTimeout;
    }

    /**
     * <p>设置读取超时时间。</p>
     *
     * @param readTimeout {@code int} 等待服务端响应数据的超时时间，单位为毫秒，默认 10000
     */
    public void setReadTimeout(int readTimeout) {
        this.readTimeout = readTimeout;
    }
}
