package io.ddd4j.boot.sample.layered;

import io.ddd4j.boot.sample.layered.infrastructure.persistence.UserMapper;
import io.ddd4j.boot.sample.layered.interfaces.UserController;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * DDD 分层架构示例启动类。
 *
 * <p>演示 ddd4j-boot 的"CRUD 优先"轨道：
 * <ul>
 *   <li>充血 Model（继承即得 save/update/delete）</li>
 *   <li>充血 Query（继承即得 page/list/one/count/exist + 断言）</li>
 *   <li>五泛型 BaseRepositoryImpl（零样板仓储）</li>
 *   <li>DDD 注解标注分层角色（@DomainEntity/@DomainRepository）</li>
 * </ul>
 *
 * @author ddd4j
 */
// 只扫描接口与持久化组件。带 @DomainEntity 的用户由每次注册或回读创建。
@SpringBootApplication(scanBasePackageClasses = {UserController.class, UserMapper.class})
@MapperScan(basePackageClasses = UserMapper.class)
public class SampleLayeredApplication {

/**
 * 构造SampleLayeredApplication对象（默认无参构造，字段由调用方逐个设置）。
 */
public SampleLayeredApplication() {
}

    /**
     * 应用启动入口。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(SampleLayeredApplication.class, args);
    }

}
