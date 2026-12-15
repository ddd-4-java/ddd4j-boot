package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.context.mock.SaTokenContextMockUtil;
import cn.dev33.satoken.stp.StpUtil;
import io.ddd4j.auth.satoken.subject.SaTokenDataSubjectProvider;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.constant.AuthConstants;
import io.ddd4j.core.constant.ContextConstants;
import io.ddd4j.core.context.ThreadContext;
import io.ddd4j.core.subject.Subject;
import io.ddd4j.core.subject.SubjectProvider;
import io.github.easy4j.validation.provider.DataScopeProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.handler.MappedInterceptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.fail;

/** 使用原生令牌会话和 Servlet 过滤链验证数据身份。 */
class SaTokenDataContextTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SaTokenEnhanceAutoConfiguration.class));

    @Test
    void dataIdentityIsExplicitAndNeverOverridesUserPolicy() {
        runner.run(context -> assertThat(context).doesNotHaveBean(DataScopeProvider.class));
        DataScopeProvider policy = (type, value) -> false;
        runner.withPropertyValues("ddd4j.auth.satoken.data-context-enabled=true")
                .withBean(DataScopeProvider.class, () -> policy)
                .run(context -> assertThat(context.getBean(DataScopeProvider.class)).isSameAs(policy));
        runner.withPropertyValues("ddd4j.auth.provider=shiro", "ddd4j.auth.satoken.data-context-enabled=true")
                .run(context -> assertThat(context).doesNotHaveBean(DataScopeProvider.class));
    }

    @Test
    void scopesByVerifiedTokenAndRejectsDuplicateOrConflictingHeaders() {
        runner.withPropertyValues("ddd4j.auth.satoken.data-context-enabled=true",
                        "ddd4j.auth.satoken.annotation-interceptor-enabled=true",
                        "ddd4j.auth.satoken.enabled=true")
                .run(context -> {
                    assertThat(context).hasSingleBean(MappedInterceptor.class);
                    SubjectProvider subjects = context.getBean(SubjectProvider.class);
                    assertThat(subjects).isInstanceOf(SaTokenDataSubjectProvider.class);
                    DataScopeProvider policy = context.getBean(DataScopeProvider.class);
                    FilterRegistrationBean<?> registration = context.getBean(FilterRegistrationBean.class);
                    SaTokenContextMockUtil.setMockContext();
                    try (ThreadContext.Scope ignored = ThreadContext.open()) {
                        assertThat(policy.hasPermissions("tenant", "t1")).isFalse();
                        AuthPrincipal principal = new AuthPrincipal().setLoginId("account").setUserId(42).setAppId("shop");
                        principal.getProfile().put(AuthConstants.FIELD_TENANT_ID, "t1");
                        Subject subject = subjects.getSubject();
                        subject.login(AuthRequest.of(principal.getLoginId()).setPrincipal(principal));
                        ThreadContext.set(ContextConstants.TENANT_ID, "outer");
                        MockHttpServletRequest valid = new MockHttpServletRequest("GET", "/orders");
                        valid.addHeader("X-Tenant-Id", "t1");
                        MockHttpServletResponse response = new MockHttpServletResponse();
                        registration.getFilter().doFilter(valid, response, (req, res) -> {
                            assertThat(policy.hasPermissions("tenant", "t1")).isTrue();
                            assertThat(policy.hasPermissions("user", "42")).isTrue();
                            assertThat(policy.hasPermissions("application", "shop")).isTrue();
                            assertThat(policy.hasPermissions("tenant", "t2")).isFalse();
                            assertThat(policy.hasPermissions("order", "42")).isFalse();
                            assertThat((Object) ThreadContext.get(ContextConstants.TENANT_ID)).isEqualTo("t1");
                        });
                        assertThat(response.getStatus()).isEqualTo(200);
                        assertThat((Object) ThreadContext.get(ContextConstants.TENANT_ID)).isEqualTo("outer");
                        for (String target : new String[]{"t2", "t1"}) {
                            MockHttpServletRequest invalid = new MockHttpServletRequest("GET", "/orders");
                            invalid.addHeader("X-Tenant-Id", target);
                            if ("t1".equals(target)) {
                                invalid.addHeader("X-Tenant-Id", target);
                            }
                            MockHttpServletResponse denied = new MockHttpServletResponse();
                            registration.getFilter().doFilter(invalid, denied, (req, res) -> fail("越权请求已进入业务"));
                            assertThat(denied.getStatus()).isEqualTo(403);
                        }
                        StpUtil.logout();
                        assertThat(policy.hasPermissions("tenant", "t1")).isFalse();
                    } finally {
                        SaTokenContextMockUtil.clearContext();
                    }
                });
    }
}
