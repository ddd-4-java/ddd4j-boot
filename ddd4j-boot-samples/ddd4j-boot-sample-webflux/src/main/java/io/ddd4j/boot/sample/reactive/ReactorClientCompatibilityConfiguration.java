package io.ddd4j.boot.sample.reactive;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.web.reactive.function.client.ReactorNettyHttpClientMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.ReactorResourceFactory;
import org.springframework.http.client.reactive.ClientHttpConnector;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;

/**
 * Boot 3.0 的客户端自动配置依赖旧版构造器签名。使用 Spring Framework 6.2 的资源工厂类型
 * 创建连接器，继续与 Netty 服务端共享 Boot 管理的资源及有序客户端定制器。
 */
@Configuration(proxyBeanMethods = false)
class ReactorClientCompatibilityConfiguration {

    @Bean
    @ConditionalOnMissingBean(ClientHttpConnector.class)
    ReactorClientHttpConnector catalogClientHttpConnector(ReactorResourceFactory resources,
            ObjectProvider<ReactorNettyHttpClientMapper> mappers) {
        ReactorNettyHttpClientMapper mapping = mappers.orderedStream().reduce(client -> client,
                (first, next) -> client -> next.configure(first.configure(client)));
        return new ReactorClientHttpConnector(resources, mapping::configure);
    }
}
