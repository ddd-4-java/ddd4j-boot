package io.ddd4j.boot.auth.satoken;

import lombok.Getter;
import java.util.Objects;

/** @deprecated 使用底座的同名身份类型。保留 3.3.x 既有调用方读取可信上下文的入口。 */
@Deprecated
@Getter
public final class SaTokenDataIdentity {
    private final String tenantId;
    private final String appId;
    private final String userId;

    SaTokenDataIdentity(io.ddd4j.auth.satoken.subject.SaTokenDataIdentity identity) {
        tenantId = identity.getTenantId();
        appId = identity.getAppId();
        userId = identity.getUserId();
    }

    /**
     * 从底座的可信上下文读取当前身份。
     *
     * @return 兼容原有调用方的身份视图，当前没有身份时返回 {@code null}
     */
    public static SaTokenDataIdentity current() {
        io.ddd4j.auth.satoken.subject.SaTokenDataIdentity identity =
                io.ddd4j.auth.satoken.subject.SaTokenDataIdentity.current();
        return Objects.isNull(identity) ? null : new SaTokenDataIdentity(identity);
    }
}
