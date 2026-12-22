package io.ddd4j.boot.cola;

import io.ddd4j.boot.cola.exception.ColaExceptionHandler;
import io.ddd4j.boot.cola.handler.Ddd4jResponseHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

/**
 * COLA 架构组件自动配置。
 *
 * <p>默认注册 CatchLog 和 {@link Ddd4jResponseHandler}，将业务异常转换为
 * {@code R} 响应。设置 {@code ddd4j.cola.enabled=false} 可关闭自动装配。</p>
 *
 * <p>业务使用领域工厂、扩展点或状态机时，按需显式引入对应 COLA 组件。
 * 保留对 COLA 包的扫描，使显式引入的组件仍可被发现。</p>
 *
 * @author ddd4j
 * @since 3.4.x
 */
@AutoConfiguration
@ConditionalOnClass(name = {
        "com.alibaba.cola.catchlog.CatchAndLog", "com.alibaba.cola.catchlog.ResponseHandlerI",
        "com.alibaba.cola.dto.Response", "com.alibaba.cola.exception.BizException"
})
@ConditionalOnProperty(prefix = "ddd4j.cola", name = "enabled", havingValue = "true", matchIfMissing = true)
@ComponentScan(basePackages = {"com.alibaba.cola"})
public class ColaAutoConfiguration {

    /**
     * 显式无参构造器，供 Spring 以自动装配方式实例化本配置类。
     */
    public ColaAutoConfiguration() {
    }

    /**
     * 为未扫描框架包的宿主注册兼容异常处理器。
     *
     * @return COLA 异常处理器
     */
    @Bean
    @ConditionalOnMissingBean
    public ColaExceptionHandler colaExceptionHandler() {
        return new ColaExceptionHandler();
    }

    /**
     * 注册 ddd4j-boot 风格的 ResponseHandler（用户可自定义 Bean 覆盖）。
     *
     * <p>让 COLA catchlog 的异常处理输出 ddd4j-boot 的 {@link io.ddd4j.core.api.R} 格式，
     * 而非 COLA 默认的 {@code Response} 格式。
     *
     * @return {@link Ddd4jResponseHandler} 实例
     */
    @Bean
    @ConditionalOnMissingBean
    public Ddd4jResponseHandler ddd4jResponseHandler() {
        return new Ddd4jResponseHandler();
    }

}
