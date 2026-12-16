package io.ddd4j.boot.sample.reactive.auth;

import io.ddd4j.core.exception.AuthenticationException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

/** 把同步的原生会话限制在单次认证调用内，跨线程时不依赖 ThreadLocal。 */
@RequiredArgsConstructor
public abstract class TradeSessions {
    private final String header;
    private final String prefix;

    /**
     * 账号与交易成员已由应用确认，交给当前引擎签发会话。
     *
     * @param username 已校验的交易账号
     * @param password 登录凭据，供需要二次验证的原生引擎使用
     * @return 原生会话令牌
     */
    protected abstract String login(String username, String password);

    /**
     * 从服务端会话恢复主体，不能从客户端接受用户或角色。
     *
     * @param token 当前请求提供的唯一令牌
     * @return 原生会话身份、权限检查和注销操作
     */
    protected abstract Session resolve(String token);

    final Session require(HttpHeaders headers) {
        List<String> values = headers.get(header);
        if (Objects.isNull(values) || values.size() != 1) {
            throw new AuthenticationException("请提供唯一的会话凭据");
        }
        String value = values.get(0);
        if (!value.regionMatches(true, 0, prefix, 0, prefix.length()) || value.contains(",")) {
            throw new AuthenticationException("会话凭据格式错误");
        }
        String token = value.substring(prefix.length()).trim();
        if (!StringUtils.hasText(token)) {
            throw new AuthenticationException("缺少会话凭据");
        }
        return resolve(token);
    }

    /** 每次请求重新解析身份，检查权限和撤销操作均只针对本次会话。 */
    @RequiredArgsConstructor
    public static final class Session {
        final String loginId;
        final Predicate<String> permitted;
        final Runnable logout;
    }
}
