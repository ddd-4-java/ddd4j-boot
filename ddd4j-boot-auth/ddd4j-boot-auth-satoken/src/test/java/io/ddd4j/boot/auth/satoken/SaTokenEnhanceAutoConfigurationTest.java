package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpInterfaceDefaultImpl;
import cn.dev33.satoken.stp.StpLogic;
import cn.dev33.satoken.stp.StpUtil;
import io.ddd4j.auth.satoken.config.Ddd4jStpLogicJwtForSimple;
import io.ddd4j.auth.satoken.subject.SaTokenSubjectDataBridge;
import io.ddd4j.auth.satoken.handler.SaInternalCheckHandler;
import io.ddd4j.auth.satoken.handler.SaMixCheckLoginHandler;
import io.ddd4j.auth.satoken.config.SaTokenRuntimeRegistration;
import io.ddd4j.boot.core.Ddd4jCoreAutoConfiguration;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.core.subject.SubjectProvider;
import io.ddd4j.core.util.SubjectKit;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SaTokenEnhanceAutoConfiguration} 契约测试。
 *
 * <p>覆盖：默认装配 / 缺类回退 / 用户 Bean 覆盖。
 */
class SaTokenEnhanceAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(SaTokenEnhanceAutoConfiguration.class));

    @Test
    void respectsAuthSelectionAndDisableSwitch() {
        runner.withPropertyValues("ddd4j.auth.provider=none")
                .run(context -> assertThat(context).doesNotHaveBean(SubjectProvider.class));
        runner.withPropertyValues("ddd4j.auth.satoken.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(SubjectProvider.class));
    }

    @Test
    void restoresSubjectAfterContextClose() {
        SubjectProvider previous = SubjectKit.subjectProvider;
        runner.withConfiguration(AutoConfigurations.of(Ddd4jCoreAutoConfiguration.class))
                .run(context -> assertThat(SubjectKit.subjectProvider).isSameAs(context.getBean(SubjectProvider.class)));
        assertThat(SubjectKit.subjectProvider).isSameAs(previous);
    }

    @Test
    void defaultAssemblyShouldRegisterAnnotationHandlers() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(SaMixCheckLoginHandler.class);
            assertThat(context).hasSingleBean(SaInternalCheckHandler.class);
            assertThat(context).hasSingleBean(SubjectProvider.class);
            assertThat(context).hasBean("ddd4jSaTokenAnnotationHandlerRegistrar");
        });
    }

    @Test
    void shouldBackOffWhenStpUtilMissing() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader("cn.dev33.satoken.stp.StpUtil"))
                .withConfiguration(AutoConfigurations.of(SaTokenEnhanceAutoConfiguration.class))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SaMixCheckLoginHandler.class);
                });
    }

    @Test
    void customSubjectProviderShouldTakePrecedence() {
        runner.withUserConfiguration(CustomSubjectProviderConfiguration.class)
                .run(context -> assertThat(context.getBean(SubjectProvider.class))
                        .isSameAs(context.getBean("customSubjectProvider")));
    }

    @Test
    void enabledSecurityPropertiesShouldConfigureSigningLogic() {
        String previousTokenName = SaManager.getConfig().getTokenName();
        StpLogic previousLogic = StpUtil.stpLogic;
        runner.withPropertyValues(
                "ddd4j.auth.satoken.enabled=true",
                "ddd4j.auth.satoken.token-namespace=orders",
                "ddd4j.auth.satoken.login-type=customer",
                "ddd4j.auth.satoken.token-ttl-seconds=180",
                "ddd4j.auth.satoken.authentication-mode=jwt-simple",
                "ddd4j.auth.satoken.jwt-secret-key=local-test-signing-secret-over-32-bytes",
                "ddd4j.auth.satoken.jwt-issuer=orders",
                "ddd4j.auth.satoken.jwt-audience=web")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(StpUtil.stpLogic).isInstanceOf(Ddd4jStpLogicJwtForSimple.class);
                    assertThat(StpUtil.stpLogic.getLoginType()).isEqualTo("customer");
                    assertThat(StpUtil.stpLogic.getConfigOrGlobal().getTokenName()).isEqualTo("orders-token");
                    assertThat(StpUtil.stpLogic.getConfigOrGlobal().getTimeout()).isEqualTo(180);
                });
        assertThat(StpUtil.stpLogic).isSameAs(previousLogic);
        assertThat(SaManager.getConfig().getTokenName()).isEqualTo(previousTokenName);
    }

    @Test
    void shouldAssemblePermissionBridgeAndBackOffForCustomStpInterface() {
        runner.run(context -> assertThat(context.getBean(StpInterface.class))
                .isInstanceOf(SaTokenSubjectDataBridge.class));
        runner.withBean(StpInterface.class, StpInterfaceDefaultImpl::new)
                .run(context -> {
                    assertThat(context).hasSingleBean(StpInterface.class);
                    assertThat(context.getBean(StpInterface.class)).isNotInstanceOf(SaTokenSubjectDataBridge.class);
                });
    }

    @Test
    void disabledSecurityShouldKeepExistingSaTokenConfiguration() {
        String tokenName = SaManager.getConfig().getTokenName();
        runner.run(context -> assertThat(SaManager.getConfig().getTokenName()).isEqualTo(tokenName));
    }

    @Test
    void customStpLogicShouldTakePrecedenceOverDdd4jSecurityProperties() {
        StpLogic previous = StpUtil.stpLogic;
        runner.withBean(StpLogic.class, () -> previous)
                .withPropertyValues("ddd4j.auth.satoken.enabled=true", "ddd4j.auth.satoken.token-namespace=override")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(SaTokenRuntimeRegistration.class);
                    assertThat(StpUtil.stpLogic).isSameAs(previous);
                });
    }

    @Test
    void invalidJwtConfigurationShouldFailStartup() {
        runner.withPropertyValues("ddd4j.auth.satoken.enabled=true",
                        "ddd4j.auth.satoken.authentication-mode=jwt-simple")
                .run(context -> assertThat(context.getStartupFailure())
                        .hasMessageContaining("jwtSecretKey"));
    }

    @Test
    void subjectDataRegistrationShouldRestorePreviousProviderOnClose() {
        SubjectDataProvider previous = SubjectKit.dataProvider;
        SubjectDataProvider provider = new SubjectDataProvider() {};
        runner.withConfiguration(AutoConfigurations.of(Ddd4jCoreAutoConfiguration.class))
                .withBean(SubjectDataProvider.class, () -> provider)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(SubjectKit.dataProvider).isSameAs(provider);
                });
        assertThat(SubjectKit.dataProvider).isSameAs(previous);
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomSubjectProviderConfiguration {

        @Bean
        SubjectProvider customSubjectProvider() {
            return new SubjectProvider() {
            };
        }
    }
}
