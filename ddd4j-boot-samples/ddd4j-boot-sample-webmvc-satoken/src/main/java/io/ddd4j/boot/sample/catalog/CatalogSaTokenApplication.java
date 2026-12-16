package io.ddd4j.boot.sample.catalog;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;

/** 使用 Sa-Token 会话的交易入口。 */
@SpringBootConfiguration
// 同一个 JAR 包含三种实现，只有选择 JPA 时才创建实体管理器工厂。
@EnableAutoConfiguration(excludeName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@Import({CatalogConfiguration.class, CatalogCqrsConfiguration.class, SessionController.class})
public class CatalogSaTokenApplication extends CatalogAuthentication {

    /** 创建使用 Sa-Token 会话的 WebMVC 启动配置。 */
    public CatalogSaTokenApplication() {
    }
    /**
     * 启动商品交易服务。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(CatalogSaTokenApplication.class, args);
    }

    @Override
    String provider() {
        return "satoken";
    }
}
