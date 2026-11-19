package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.api.ApiCode;
import io.ddd4j.core.api.R;
import io.ddd4j.core.constant.Constants;
import io.ddd4j.core.constant.XHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.Marker;
import org.slf4j.MarkerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

import java.io.IOException;
import java.util.Enumeration;
import java.util.Objects;

/**
 * 从当前令牌解析数据身份，并记录请求最终的授权结果。
 */
@Slf4j
final class SaTokenDataContextFilter extends OncePerRequestFilter {

    static final String IDENTITY_ATTRIBUTE = SaTokenDataContextFilter.class.getName() + ".identity";
    private static final Marker ACCESS_MARKER = MarkerFactory.getMarker(Constants.ACCESS_MARKER);

    private final ObjectMapper json;
    private final ApplicationEventPublisher events;

    SaTokenDataContextFilter(ObjectMapper json, ApplicationEventPublisher events) {
        this.json = json;
        this.events = events;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SaTokenDataIdentity identity = SaTokenDataSubjectProvider.currentIdentity(StpUtil.stpLogic);
        if (Objects.isNull(identity)) {
            chain.doFilter(request, response);
            return;
        }
        request.setAttribute(IDENTITY_ATTRIBUTE, identity);
        int status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        try {
            if (matches(request, "X-Tenant-Id", identity.getTenantId())
                    && matches(request, XHeaders.X_APP_ID, identity.getAppId())
                    && matches(request, "X-User-Id", identity.getUserId())) {
                chain.doFilter(request, response);
            } else {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                json.writeValue(response.getOutputStream(), R.of(ApiCode.FORBIDDEN));
            }
            status = response.getStatus();
        } finally {
            if (!request.isAsyncStarted()) {
                Object pattern = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                audit(identity, request.getMethod(), status, Objects.toString(pattern, null));
            }
        }
    }

    private static boolean matches(HttpServletRequest request, String name, String expected) {
        Enumeration<String> values = request.getHeaders(name);
        return !values.hasMoreElements()
                || (expected.equals(values.nextElement()) && !values.hasMoreElements());
    }

    private void audit(SaTokenDataIdentity identity, String method, int status, String route) {
        log.info(ACCESS_MARKER, "Sa-Token data access method={} status={} tenantId={} appId={} userId={} route={}",
                method, status, identity.getTenantId(), identity.getAppId(), identity.getUserId(), route);
        try {
            events.publishEvent(new SaTokenDataAccessAudit(identity, method, status, route));
        } catch (RuntimeException exception) {
            log.warn("Sa-Token data audit listener failed: {}", exception.getClass().getSimpleName());
        }
    }
}
