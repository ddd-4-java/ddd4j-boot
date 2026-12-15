package io.ddd4j.boot.auth.satoken;

import io.ddd4j.auth.satoken.subject.SaTokenDataAccessAudit;
import io.ddd4j.auth.satoken.subject.SaTokenDataIdentity;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import io.ddd4j.core.constant.ContextConstants;
import io.ddd4j.core.context.ThreadContext;
import io.ddd4j.core.exception.AuthorizationException;
import io.ddd4j.kit.lang.JsonKit;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.Collections;
import java.util.Objects;

/** 每次 Servlet 调度重新校验当前令牌，包括异步重入。线程交还容器前无条件恢复原上下文。 */
final class SaTokenDataContextFilter extends OncePerRequestFilter {
    private final ApplicationEventPublisher events;

    SaTokenDataContextFilter(ApplicationEventPublisher events) {
        this.events = events;
    }

    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SaTokenDataIdentity identity = SaTokenDataIdentity.bindCurrentRequest();
        int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        try (ThreadContext.Scope ignored = ThreadContext.open()) {
            bind(identity);
            if (Objects.nonNull(identity)) {
                try {
                    identity.requireMatchingTargets(name -> Collections.list(request.getHeaders(name)));
                } catch (AuthorizationException denied) {
                    status = HttpServletResponse.SC_FORBIDDEN;
                    response.setStatus(status);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.setCharacterEncoding("UTF-8");
                    response.getWriter().write(JsonKit.toJson(R.of(ApiCode.FORBIDDEN)));
                    return;
                }
            }
            chain.doFilter(request, response);
            status = response.getStatus();
        } finally {
            if (Objects.nonNull(identity) && !request.isAsyncStarted()) {
                Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                SaTokenDataAccessAudit.publish(identity, request.getMethod(), Objects.toString(route, null),
                        status, events::publishEvent);
            }
        }
    }

    static void bind(SaTokenDataIdentity identity) {
        if (Objects.isNull(identity)) {
            // ThreadContext.set(key, null) 会保留旧值，必须显式移除三个不可信标识。
            ThreadContext.remove(SaTokenDataIdentity.class);
            ThreadContext.remove(ContextConstants.TENANT_ID);
            ThreadContext.remove(ContextConstants.APP_ID);
            ThreadContext.remove(ContextConstants.USER_ID);
            return;
        }
        ThreadContext.put(SaTokenDataIdentity.class, identity);
        ThreadContext.set(ContextConstants.TENANT_ID, identity.getTenantId());
        ThreadContext.set(ContextConstants.APP_ID, identity.getAppId());
        ThreadContext.set(ContextConstants.USER_ID, identity.getUserId());
    }
}
