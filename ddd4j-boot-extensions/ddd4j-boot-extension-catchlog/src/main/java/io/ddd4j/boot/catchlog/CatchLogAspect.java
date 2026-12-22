package io.ddd4j.boot.catchlog;

import io.ddd4j.core.exception.AuthenticationException;
import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.core.exception.IdempotentException;
import io.ddd4j.core.invocation.InvocationExceptionTranslator;
import io.ddd4j.core.invocation.InvocationFailure;
import io.ddd4j.core.invocation.InvocationResponseHandler;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.Order;

import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;

/** 在默认事务拦截器外翻译同步失败。流式结果原样返回，不订阅、阻塞或改变取消信号。 */
@Aspect
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
@Slf4j
public class CatchLogAspect {
    private final InvocationExceptionTranslator translator;
    private final InvocationResponseHandler handler;
    private final CatchLogProperties properties;

    /**
     * 创建同步调用切面。
     *
     * @param translator 异常翻译器
     * @param handler 返回值适配器
     * @param properties 日志设置
     */
    public CatchLogAspect(InvocationExceptionTranslator translator, InvocationResponseHandler handler,
                          CatchLogProperties properties) {
        this.translator = translator;
        this.handler = handler;
        this.properties = properties;
    }

    /**
     * 执行应用服务调用，记录耗时并转换可处理的同步异常。
     *
     * @param call Spring 代理的公开调用
     * @return 业务结果或与声明类型兼容的失败响应
     * @throws Throwable 不可转换的原始异常
     */
    @Around("execution(public * *(..)) && (@within(io.ddd4j.annotation.invocation.CatchAndLog) || "
            + "@annotation(io.ddd4j.annotation.invocation.CatchAndLog))")
    public Object invoke(ProceedingJoinPoint call) throws Throwable {
        if (AnnotatedElementUtils.isAnnotated(call.getTarget().getClass(), "com.alibaba.cola.catchlog.CatchAndLog")) {
            return call.proceed();
        }
        MethodSignature method = (MethodSignature) call.getSignature();
        long start = System.nanoTime();
        if (properties.isLogRequest()) {
            log.debug("调用 {}", method.toShortString());
        }
        try {
            Object result = call.proceed();
            if (properties.isLogResponse()) {
                log.debug("调用完成 {} 返回类型 {}", method.toShortString(), method.getReturnType().getName());
            }
            return result;
        } catch (RuntimeException cause) {
            if (cause instanceof SecurityException || cause instanceof AuthenticationException
                    || cause instanceof AuthorizationException || cause instanceof IdempotentException
                    || cause instanceof CancellationException) {
                throw cause;
            }
            if (properties.isLogException()) {
                log.error("应用服务调用失败 {}", method.toShortString(), cause);
            }
            Optional<InvocationFailure> failure = translator.translate(cause);
            if (failure.isPresent()) {
                Class<?> type = method.getReturnType();
                Object response = handler.handle(type, failure.get());
                if (type.isInstance(response)) {
                    return response;
                }
            }
            throw cause;
        } finally {
            if (properties.isLogDuration()) {
                long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                if (elapsed >= properties.getSlowThreshold().toMillis()) {
                    log.warn("慢调用 {} 耗时 {} ms", method.toShortString(), elapsed);
                } else {
                    log.debug("调用 {} 耗时 {} ms", method.toShortString(), elapsed);
                }
            }
        }
    }
}
