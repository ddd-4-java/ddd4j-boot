package io.ddd4j.boot.sample.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;

/** 本机商品交易入口。 */
@SpringBootConfiguration
// 同一个 JAR 包含三种实现，只有选择 JPA 时才创建实体管理器工厂。
@EnableAutoConfiguration(excludeName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@Import({CatalogConfiguration.class})
public class CatalogApplication {

    /** 创建 WebMVC 商品交易示例的启动配置。 */
    public CatalogApplication() {
    }
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(CatalogApplication.class, args);
    }
}
