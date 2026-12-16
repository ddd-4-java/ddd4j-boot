package io.ddd4j.boot.sample.auth.shiro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ddd4j-boot-auth + Shiro 示例启动类。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
@SpringBootApplication
public class ShiroAuthApplication {

    /**
     * 启动示例应用。
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(ShiroAuthApplication.class, args);
    }

}
