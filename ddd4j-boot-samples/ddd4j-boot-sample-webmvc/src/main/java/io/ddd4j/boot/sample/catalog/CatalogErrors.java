package io.ddd4j.boot.sample.catalog;

import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.AuthenticationException;
import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.boot.sample.trade.adapter.http.spring.TradeFailureHandler;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 交易异常优先于通用兜底，保留共享适配器的 400、404、409 语义。 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class CatalogErrors extends TradeFailureHandler {

    /** 将交易异常映射为保留业务状态码的 HTTP 响应。 */
    public CatalogErrors() {
    }
    /**
     * 登录失败或会话过期。
     *
     * @return HTTP 401 响应
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<R<Void>> unauthenticated() {
        return ResponseEntity.status(401).body(R.of(401, "登录凭据无效或会话已失效"));
    }

    /**
     * 拒绝越权交易。
     *
     * @return HTTP 403 响应
     */
    @ExceptionHandler(AuthorizationException.class)
    public ResponseEntity<R<Void>> forbidden() {
        return ResponseEntity.status(403).body(R.of(403, "无权执行此操作"));
    }
}
