package io.ddd4j.boot.sample.reactive;

import io.ddd4j.boot.sample.trade.adapter.http.endpoint.ReactiveCatalogApi;
import io.ddd4j.boot.sample.trade.app.executor.ReactiveCatalogCommands;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** 让普通查询与投影查询共享 R2DBC 交易服务，写入复用 Boot 收集的命令执行器。 */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import({ReactiveCatalogConfiguration.class, ReactiveCqrsController.class})
public class ReactiveCqrsApplication {

    /** 创建分离订单读写模型的 WebFlux 启动配置。 */
    public ReactiveCqrsApplication() {
    }
    /**
     * 启动支持显式重建订单投影的响应式交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ReactiveCqrsApplication.class, args);
    }

    @Bean
    ReactiveCatalogCommands reactiveCatalogCommands(ReactiveCatalogApi api) {
        return new ReactiveCatalogCommands(api.service());
    }
}
