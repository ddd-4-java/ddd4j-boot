package io.ddd4j.boot.sample.client.order.config;

import lombok.extern.slf4j.Slf4j;
import io.ddd4j.boot.sample.client.order.api.OrderServiceClient;
import io.ddd4j.boot.sample.client.order.impl.OrderServiceClientImpl;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 订单服务客户端自动配置。
 *
 * <p>当应用已提供 HTTP 客户端或订单客户端时，保留对应的自定义 Bean。</p>
 */
@AutoConfiguration
@EnableConfigurationProperties(OrderClientProperties.class)
@Slf4j
public class OrderClientAutoConfiguration {


    /**
     * <p>使用配置的连接与读取超时创建同步 HTTP 客户端。</p>
     *
     * @param properties {@code OrderClientProperties} 以毫秒为单位的超时配置
     * @return {@code RestClient} 使用简单 HTTP 请求工厂的客户端
     */
    @Bean
    @ConditionalOnMissingBean
    public RestClient restClient(OrderClientProperties properties) {
        ClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        ((SimpleClientHttpRequestFactory) factory).setConnectTimeout(properties.getConnectTimeout());
        ((SimpleClientHttpRequestFactory) factory).setReadTimeout(properties.getReadTimeout());

        RestClient restClient = RestClient.builder()
                .requestFactory(factory)
                .build();

        log.info("订单服务客户端 RestClient 初始化完成，baseUrl: {}", properties.getBaseUrl());
        return restClient;
    }

    /**
     * <p>使用容器中的 HTTP 客户端访问配置指定的订单服务。</p>
     *
     * @param restClient {@code RestClient} 默认或由应用提供的 HTTP 客户端
     * @param properties {@code OrderClientProperties} 订单服务连接配置
     * @return {@code OrderServiceClient} 绑定订单服务根地址的同步客户端
     */
    @Bean
    @ConditionalOnMissingBean
    public OrderServiceClient orderServiceClient(
            RestClient restClient,
            OrderClientProperties properties) {
        log.info("订单服务客户端初始化完成，baseUrl: {}", properties.getBaseUrl());
        return new OrderServiceClientImpl(restClient, properties.getBaseUrl());
    }
}
