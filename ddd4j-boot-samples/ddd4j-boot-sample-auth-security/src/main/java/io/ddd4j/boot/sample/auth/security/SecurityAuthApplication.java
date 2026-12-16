package io.ddd4j.boot.sample.auth.security;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ddd4j-boot-auth + Spring Security 示例启动类。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@SpringBootApplication
public class SecurityAuthApplication {

    /**
     * 启动示例应用。
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(SecurityAuthApplication.class, args);
    }

}
