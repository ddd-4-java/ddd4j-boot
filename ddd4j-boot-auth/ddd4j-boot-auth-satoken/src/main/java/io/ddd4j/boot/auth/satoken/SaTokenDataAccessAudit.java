package io.ddd4j.boot.auth.satoken;

import lombok.Getter;

/**
 * 已认证数据请求的审计投影，可由 Spring 事件监听器接入应用审计存储。
 */
@Getter
public final class SaTokenDataAccessAudit {

    private final SaTokenDataIdentity identity;
    private final String method;
    private final int status;
    private final String route;

    SaTokenDataAccessAudit(SaTokenDataIdentity identity, String method, int status, String route) {
        this.identity = identity;
        this.method = method;
        this.status = status;
        this.route = route;
    }
}
