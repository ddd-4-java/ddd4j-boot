package io.ddd4j.boot.sample;

import lombok.extern.slf4j.Slf4j;
import io.ddd4j.boot.sample.entity.MyEvent;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.CollectionOptions;
import org.springframework.data.mongodb.core.MongoOperations;

/** 示例应用入口。 */
@SpringBootApplication
@Slf4j
public class DemoApplication implements CommandLineRunner {

    /**
     * 启动示例应用。
     * @param args 命令行参数
     * @throws Exception 启动或执行示例时发生错误
     */
    public static void main(String[] args) throws Exception {
        SpringApplication.run(DemoApplication.class, args);
    }

    /**
     * {@return 为应用配置指标的注册表定制器}
     * @param applicationName 应用名称
     */
    @Bean
    public MeterRegistryCustomizer<MeterRegistry> configurer(
            @Value("${spring.application.name}") String applicationName) {
        return (registry) -> registry.config().commonTags("application", applicationName);
    }

    @Override
    public void run(String... args) throws Exception {
        log.info("Spring Boot Application（ddd4j-boot-Demo） Started !");
    }

    /**
     * {@return 应用启动时初始化示例数据的任务}
     * @param mongo 响应式MongoDB操作接口
     */
    @Bean
    public CommandLineRunner initData(MongoOperations mongo) {  // 2
        return (String... args) -> {    // 3
            mongo.dropCollection(MyEvent.class);    // 4
            mongo.createCollection(MyEvent.class, CollectionOptions.empty().size(200).capped()); // 5
        };
    }

}
