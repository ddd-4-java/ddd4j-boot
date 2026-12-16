package io.ddd4j.boot.sample.catalog;

import io.ddd4j.core.api.R;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.exception.AuthenticationException;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.kit.lang.StrKit;
import io.ddd4j.boot.sample.trade.app.rbac.RbacService;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMember;
import io.ddd4j.boot.sample.trade.app.rbac.TradeMembership;
import io.ddd4j.boot.sample.trade.client.vo.LoginVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.NoSuchElementException;

/** 用户身份来自服务端账号，主体由所选 Boot 鉴权适配器提供。 */
@RestController
@RequestMapping("/auth")
public class SessionController {
    private final SubjectProvider subjects;
    private final RbacService accounts;
    private final TradeMembership members;

    /**
     * 校验业务账号并交由原生框架创建会话。
     *
     * @param login 登录名
     * @param password 用户提交的凭据
     * @param engine 宿主选择的鉴权实现
     * @return 本次会话的令牌
     */
    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public R<LoginVO> login(@RequestParam("username") String login,
                            @RequestParam("password") String password,
                            @Value("${catalog.auth}") String engine) {
        if (StrKit.isBlank(login) || StrKit.isBlank(password)) {
            throw new AuthenticationException("缺少登录凭据");
        }
        try {
            accounts.authenticate(login, password);
        } catch (IllegalArgumentException | NoSuchElementException failure) {
            throw new AuthenticationException("登录凭据无效");
        }
        members.require(login);
        AuthRequest request = AuthRequest.of(login)
                .setPrincipal(new AuthPrincipal().setLoginId(login).setUserId(login));
        if ("shiro".equals(engine)) {
            request.extra("credential", password);
        }
        return R.success(new LoginVO(subjects.getSubject().login(request)));
    }

    /**
     * 查询当前主体的业务成员信息。
     *
     * @return 服务器核验的成员
     */
    @GetMapping("/me")
    public R<TradeMember> me() {
        return R.success(members.require(subjects.getSubject().getLoginIdAsString()));
    }

    /**
     * 撤销当前会话。
     *
     * @return 登出结果
     */
    @PostMapping("/logout")
    public R<Void> logout() {
        subjects.getSubject().logout();
        return R.success();
    }

    /**
     * 将登录和注销操作连接到当前认证引擎及交易成员服务。
     *
     * @param subjects 当前认证引擎的身份提供者
     * @param accounts 校验登录账号的服务
     * @param members 查询交易成员和租户关系的服务
     */
    public SessionController(final SubjectProvider subjects, final RbacService accounts, final TradeMembership members) {
        this.subjects = subjects;
        this.accounts = accounts;
        this.members = members;
    }
}
