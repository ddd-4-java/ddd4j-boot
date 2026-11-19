package io.ddd4j.boot.auth.satoken;

import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.constant.AuthConstants;
import io.ddd4j.core.context.ThreadContext;
import lombok.Getter;
import org.springframework.util.StringUtils;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * 当前 Servlet 请求经会话验证的租户、应用和用户标识。
 */
@Getter
public final class SaTokenDataIdentity {

    private final String tenantId;
    private final String appId;
    private final String userId;

    private SaTokenDataIdentity(String tenantId, String appId, String userId) {
        this.tenantId = tenantId;
        this.appId = appId;
        this.userId = userId;
    }

    /**
     * 读取本次请求绑定的可信数据身份。
     *
     * @return 完整的可信身份，未建立时返回 null
     */
    public static SaTokenDataIdentity current() {
        return (SaTokenDataIdentity) ThreadContext.get(SaTokenDataIdentity.class);
    }

    static SaTokenDataIdentity from(AuthPrincipal principal) {
        if (Objects.isNull(principal) || Objects.isNull(principal.getProfile())) {
            return null;
        }
        String tenantId = identifier(principal.getProfile().get(AuthConstants.FIELD_TENANT_ID));
        String appId = identifier(principal.getAppId());
        String userId = identifier(principal.getUserId());
        return create(tenantId, appId, userId);
    }

    static SaTokenDataIdentity fromSession(Map<?, ?> session) {
        return create(identifier(session.get("tenantId")), identifier(session.get("appId")),
                identifier(session.get("userId")));
    }

    private static SaTokenDataIdentity create(String tenantId, String appId, String userId) {
        if (Objects.isNull(tenantId) || Objects.isNull(appId) || Objects.isNull(userId)) {
            return null;
        }
        return new SaTokenDataIdentity(tenantId, appId, userId);
    }

    static String identifier(Object value) {
        if (!(value instanceof String || value instanceof Number || value instanceof UUID)) {
            return null;
        }
        String text = value.toString();
        return StringUtils.hasText(text) && text.chars().noneMatch(Character::isISOControl) ? text : null;
    }
}
