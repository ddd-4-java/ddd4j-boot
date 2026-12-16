package io.ddd4j.boot.sample.reactive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;

/** 本机 R2DBC 交易入口。 */
@SpringBootConfiguration
@EnableAutoConfiguration
@Import(ReactiveCatalogConfiguration.class)
public class ReactiveCatalogApplication {

    /** 创建使用 R2DBC 访问交易数据的 WebFlux 启动配置。 */
    public ReactiveCatalogApplication() {
    }
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ReactiveCatalogApplication.class, args);
    }
}
