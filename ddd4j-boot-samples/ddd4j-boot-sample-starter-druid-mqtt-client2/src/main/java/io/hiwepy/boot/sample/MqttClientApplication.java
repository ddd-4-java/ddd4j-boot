package io.hiwepy.boot.sample;

import lombok.extern.slf4j.Slf4j;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;

/** MQTT客户端启动入口。 */
@EnableCaching(proxyTargetClass = true)
@EnableScheduling
@SpringBootApplication
@Slf4j
public class MqttClientApplication implements CommandLineRunner {

    /**
     * 启动示例应用。
     * @param args 命令行参数
     * @throws Exception 启动或执行示例时发生错误
     */
    public static void main(String[] args) throws Exception {
        SpringApplication.run(MqttClientApplication.class, args);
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
        log.info("Spring Boot Application（Mica-Mqtt-Client） Started !");
    }

}
