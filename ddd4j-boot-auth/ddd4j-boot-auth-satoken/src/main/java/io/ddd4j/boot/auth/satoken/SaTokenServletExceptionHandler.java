package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import cn.dev33.satoken.exception.SaTokenException;
import io.ddd4j.auth.spring.satoken.SaTokenExceptionHandler;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.AuthenticationException;
import io.ddd4j.core.exception.AuthorizationException;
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

    @Override
    @ExceptionHandler(SaTokenException.class)
    public ResponseEntity<R<String>> accessDeniedException(SaTokenException exception) {
        if (exception instanceof NotPermissionException || exception instanceof NotRoleException) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(R.of(exception.getCode(), exception.getMessage()));
        }
        if (exception instanceof NotLoginException) {
            // Sa-Token 的异常消息可能包含请求携带的令牌。
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(R.of(exception.getCode(), ApiCode.UNAUTHORIZED.getDesc()));
        }
        return super.accessDeniedException(exception);
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<R<String>> authenticationFailed(AuthenticationException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(R.of(ApiCode.UNAUTHORIZED));
    }

    @ExceptionHandler(AuthorizationException.class)
    public ResponseEntity<R<String>> authorizationFailed(AuthorizationException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(R.of(ApiCode.FORBIDDEN));
    }
}
