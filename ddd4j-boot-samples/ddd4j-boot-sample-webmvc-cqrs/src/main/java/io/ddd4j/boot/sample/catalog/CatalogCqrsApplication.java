package io.ddd4j.boot.sample.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.context.annotation.Import;

/** 分离订单读写模型的交易入口。 */
@SpringBootConfiguration
// 同一个 JAR 包含三种实现，只有选择 JPA 时才创建实体管理器工厂。
@EnableAutoConfiguration(exclude = HibernateJpaAutoConfiguration.class)
@Import({CatalogConfiguration.class, CatalogCqrsConfiguration.class})
public class CatalogCqrsApplication {
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(CatalogCqrsApplication.class, args);
    }
}
