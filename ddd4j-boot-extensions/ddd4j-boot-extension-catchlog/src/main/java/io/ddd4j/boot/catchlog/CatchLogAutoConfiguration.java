package io.ddd4j.boot.catchlog;

import io.ddd4j.annotation.invocation.CatchAndLog;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.BizRuntimeException;
import io.ddd4j.core.invocation.InvocationExceptionTranslator;
import io.ddd4j.core.invocation.InvocationFailure;
import io.ddd4j.core.invocation.InvocationResponseHandler;
import org.aspectj.lang.ProceedingJoinPoint;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.util.StringUtils;

import java.util.Objects;
import java.util.Optional;

/** 为显式标注的应用服务提供原生拦截，不扫描第三方组件。 */
@AutoConfiguration
@EnableAspectJAutoProxy
@ConditionalOnClass({CatchAndLog.class, ProceedingJoinPoint.class, InvocationFailure.class})
@ConditionalOnProperty(prefix = "ddd4j.catchlog", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(CatchLogProperties.class)
public class CatchLogAutoConfiguration {
    /** 创建服务调用自动配置。 */
    public CatchLogAutoConfiguration() {
    }

    /**
     * 保留业务错误码并隐藏系统异常详情。
     *
     * @return 默认异常翻译器
     */
    @Bean
    @ConditionalOnMissingBean
    public InvocationExceptionTranslator invocationExceptionTranslator() {
        return cause -> {
            if (cause instanceof BizRuntimeException) {
                BizRuntimeException business = (BizRuntimeException) cause;
                Integer code = Objects.nonNull(business.getCode()) ? business.getCode() : ApiCode.FAIL.getCode();
                String message = StringUtils.hasText(business.getMessage())
                        ? business.getMessage() : ApiCode.FAIL.getDesc();
                return Optional.of(new InvocationFailure(code, message));
            }
            return Optional.of(new InvocationFailure(ApiCode.SERVER_ERROR.getCode(), ApiCode.SERVER_ERROR.getDesc()));
        };
    }

    /**
     * 仅适配明确声明为 R 的同步调用。
     *
     * @return 失败响应适配器
     */
    @Bean
    @ConditionalOnMissingBean
    public InvocationResponseHandler invocationResponseHandler() {
        return (type, failure) -> type == R.class ? R.of(failure.getCode(), failure.getMessage()) : null;
    }

    /**
     * 使用宿主提供的翻译器和适配器装配切面。
     *
     * @param translator 异常翻译器
     * @param handler 返回值适配器
     * @param properties 日志设置
     * @return 宿主可替换的服务调用切面
     */
    @Bean
    @ConditionalOnMissingBean
    public CatchLogAspect catchLogAspect(InvocationExceptionTranslator translator,
                                         InvocationResponseHandler handler, CatchLogProperties properties) {
        return new CatchLogAspect(translator, handler, properties);
    }
}
