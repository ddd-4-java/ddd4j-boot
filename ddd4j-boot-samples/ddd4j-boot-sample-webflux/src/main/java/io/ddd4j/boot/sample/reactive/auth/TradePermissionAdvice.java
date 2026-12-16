package io.ddd4j.boot.sample.reactive.auth;

import io.ddd4j.boot.sample.reactive.ReactiveCatalogTradeController;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMember;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMembership;
import io.ddd4j.boot.sample.trade.app.rbac.TradePermission;
import io.ddd4j.core.exception.AuthorizationException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.reactive.HandlerMapping;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.List;
import java.util.Objects;

/** 按实际匹配的交易方法校验权限，新增方法漏标权限时默认拒绝。 */
@ControllerAdvice(assignableTypes = ReactiveCatalogTradeController.class)
@RequiredArgsConstructor
class TradePermissionAdvice {
    private final TradeSessions sessions;
    private final TradeMembership members;

    /** WebFlux 会等待 Mono&lt;Void&gt; 完成后才解析交易控制器参数并执行业务方法。 */
    @ModelAttribute
    public Mono<Void> authorize(ServerWebExchange exchange) {
        return Mono.<Void>fromRunnable(() -> {
            HttpHeaders headers = exchange.getRequest().getHeaders();
            TradeSessions.Session session = sessions.require(headers);
            TradeMember member = members.require(session.loginId);
            List<String> tenants = headers.get("X-Tenant-Id");
            if (Objects.isNull(tenants) || tenants.size() != 1 || !member.getTenantId().equals(tenants.get(0))) {
                throw new AuthorizationException("当前账号未获授权访问该租户");
            }
            Object handler = exchange.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE);
            TradePermission permission = handler instanceof HandlerMethod
                    ? ((HandlerMethod) handler).getMethodAnnotation(TradePermission.class) : null;
            if (Objects.isNull(permission) || !session.permitted.test(permission.value().getCode())) {
                throw new AuthorizationException("没有交易操作权限");
            }
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
