package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.dao.SaTokenDao;
import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpLogic;
import io.ddd4j.auth.satoken.subject.SaTokenSubject;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectProvider;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.auth.session.AuthSessionConfig;
import io.ddd4j.core.subject.Subject;
import org.springframework.beans.BeanUtils;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 为每次登录保留令牌级主体，避免同一账号的其他登录改变当前会话身份。
 */
final class SaTokenDataSubjectProvider extends SaTokenSubjectProvider {

    private static final String TOKEN_CONTEXT = SaTokenDataSubjectProvider.class.getName() + ".context";

    @Override
    public Subject getSubject() {
        return new TokenSubject(null);
    }

    @Override
    public Subject getSubject(String realm) {
        return new TokenSubject(realm);
    }

    static SaTokenDataIdentity currentIdentity(StpLogic logic) {
        Map<?, ?> context = verifiedTokenContext(logic);
        return Objects.nonNull(context) ? SaTokenDataIdentity.fromSession(context) : null;
    }

    private static AuthPrincipal currentTokenPrincipal(StpLogic logic) {
        Map<?, ?> context = verifiedTokenContext(logic);
        return Objects.nonNull(context) && context.get("principal") instanceof AuthPrincipal principal
                ? principal : null;
    }

    private static Map<?, ?> verifiedTokenContext(StpLogic logic) {
        String token = logic.getTokenValue();
        if (!StringUtils.hasText(token) || !logic.isValidToken(token)
                || logic.getTokenActiveTimeoutByToken(token) == SaTokenDao.NOT_VALUE_EXPIRE) {
            return null;
        }
        SaSession tokenSession = logic.getTokenSessionByToken(token, false);
        if (Objects.isNull(tokenSession) || !(tokenSession.get(TOKEN_CONTEXT) instanceof Map<?, ?> context)) {
            return null;
        }
        // 使用已有验证路径核对 JWT 签名、账号体系及服务端会话映射。
        return Objects.nonNull(new SaTokenSubject(logic.getLoginType()).verify(token)) ? context : null;
    }

    private static void bindTokenContext(StpLogic logic, String token, AuthPrincipal principal) {
        Map<String, Object> context = new HashMap<>();
        context.put("principal", principal);
        SaTokenDataIdentity identity = SaTokenDataIdentity.from(principal);
        if (Objects.nonNull(identity)) {
            context.put("tenantId", identity.getTenantId());
            context.put("appId", identity.getAppId());
            context.put("userId", identity.getUserId());
        }
        try {
            logic.getTokenSessionByToken(token, true).set(TOKEN_CONTEXT, context);
        } catch (RuntimeException failure) {
            try {
                logic.logoutByTokenValue(token);
            } catch (RuntimeException cleanupFailure) {
                failure.addSuppressed(cleanupFailure);
            }
            throw failure;
        }
    }

    private static final class TokenSubject extends SaTokenSubject {

        private final String realm;

        private TokenSubject(String realm) {
            super(realm);
            this.realm = realm;
        }

        @Override
        public String login(AuthRequest request) {
            AuthSessionConfig original = request.getSessionConfig();
            AuthSessionConfig session = new AuthSessionConfig();
            if (Objects.nonNull(original)) {
                if (StringUtils.hasText(original.getPresetToken())) {
                    throw new IllegalArgumentException("Data context requires a new server-generated token");
                }
                BeanUtils.copyProperties(original, session, "timeout");
                if (original.hasTimeoutOverride()) {
                    session.setTimeout(original.getTimeout());
                }
            }
            session.setShare(false);
            AuthRequest login = AuthRequest.of(request.getLoginId()).setRealm(request.getRealm())
                    .setPrincipal(request.getPrincipal()).setExtra(request.getExtra()).setSessionConfig(session);
            String token = super.login(login);
            if (Objects.nonNull(login.getPrincipal())) {
                String loginRealm = StringUtils.hasText(login.getRealm()) ? login.getRealm() : realm;
                bindTokenContext(stpLogic(loginRealm), token, login.getPrincipal());
            }
            return token;
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends AuthPrincipal> T getPrincipal() {
            AuthPrincipal tokenPrincipal = currentTokenPrincipal(stpLogic(realm));
            return Objects.nonNull(tokenPrincipal) ? (T) tokenPrincipal : super.getPrincipal();
        }

        @Override
        @SuppressWarnings("unchecked")
        public <T extends AuthPrincipal> T getPrincipalByLoginId(Object loginId) {
            if (Objects.nonNull(loginId) && SaManager.getSaTokenContext().isValid()) {
                StpLogic logic = stpLogic(realm);
                String token = logic.getTokenValue();
                if (StringUtils.hasText(token)
                        && Objects.equals(String.valueOf(loginId), String.valueOf(logic.getLoginIdByToken(token)))) {
                    AuthPrincipal tokenPrincipal = currentTokenPrincipal(logic);
                    if (Objects.nonNull(tokenPrincipal)) {
                        return (T) tokenPrincipal;
                    }
                }
            }
            return super.getPrincipalByLoginId(loginId);
        }
    }
}
