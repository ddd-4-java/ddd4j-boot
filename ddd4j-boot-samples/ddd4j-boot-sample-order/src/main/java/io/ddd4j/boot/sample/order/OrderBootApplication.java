package io.ddd4j.boot.sample.order;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 独立订单示例入口，使用本模块内的订单领域模型与应用服务。
 */
@SpringBootApplication
public class OrderBootApplication {

    /** 创建订单示例的启动配置。 */
    public OrderBootApplication() {
    }

    /**
     * 启动独立订单示例。
     *
     * @param args Spring Boot 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(OrderBootApplication.class, args);
    }
}
