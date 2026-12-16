package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import io.ddd4j.auth.spring.satoken.SaTokenExceptionHandler;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 保留 Ddd4j 的认证响应格式，区分会话失效和授权拒绝。
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE + 100)
public class SaTokenServletExceptionHandler extends SaTokenExceptionHandler {

    /**
     * 创建区分会话失效和授权拒绝的 Sa-Token 异常处理器。
     */
    public SaTokenServletExceptionHandler() {
    }

    @Override
    @ExceptionHandler(SaTokenException.class)
    public ResponseEntity<R<String>> accessDeniedException(SaTokenException exception) {
        if (exception instanceof NotPermissionException || exception instanceof NotRoleException) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(R.of(exception.getCode(), exception.getMessage()));
        }
        // 原生异常消息可能携带请求令牌，认证失败仅返回通用提示。
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(R.of(exception.getCode(), ApiCode.UNAUTHORIZED.getDesc()));
    }

}
