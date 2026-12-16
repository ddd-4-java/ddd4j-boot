package io.ddd4j.boot.sample.reactive.auth;

import io.ddd4j.annotation.api.RawResponse;
import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMember;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMembership;
import io.ddd4j.boot.sample.trade.client.vo.LoginVO;
import io.ddd4j.core.api.R;
import io.ddd4j.core.exception.AuthenticationException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.NoSuchElementException;

/** 异步读取表单，仅在工作线程调用同步账号服务和会话引擎。 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
class ReactiveSessionController {
    private final TradeSessions sessions;
    private final RbacService accounts;
    private final TradeMembership members;

    @RawResponse
    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public Mono<R<LoginVO>> login(ServerWebExchange exchange) {
        return exchange.getFormData().publishOn(Schedulers.boundedElastic()).map(form -> {
            String login = form.getFirst("username");
            String password = form.getFirst("password");
            if (!StringUtils.hasText(login) || !StringUtils.hasText(password)
                    || form.get("username").size() != 1 || form.get("password").size() != 1) {
                throw new AuthenticationException("登录凭据格式错误");
            }
            try {
                accounts.authenticate(login, password);
            } catch (IllegalArgumentException | NoSuchElementException failure) {
                throw new AuthenticationException("登录凭据无效");
            }
            members.require(login);
            return R.success(new LoginVO(sessions.login(login, password)));
        });
    }

    @RawResponse
    @GetMapping("/me")
    public Mono<R<TradeMember>> me(ServerWebExchange exchange) {
        return Mono.fromCallable(() -> R.success(members.require(sessions.require(exchange.getRequest().getHeaders()).loginId)))
                .subscribeOn(Schedulers.boundedElastic());
    }

    @RawResponse
    @PostMapping("/logout")
    public Mono<R<Void>> logout(ServerWebExchange exchange) {
        return Mono.fromCallable(() -> {
            sessions.require(exchange.getRequest().getHeaders()).logout.run();
            return R.<Void>success();
        }).subscribeOn(Schedulers.boundedElastic());
    }
}
