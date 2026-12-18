package io.ddd4j.boot.data.datascope;

import io.github.easy4j.validation.constraints.RequiresDataPermissions;
import io.github.easy4j.validation.constraintvalidators.RequiresDataPermissionsValidator;
import io.github.easy4j.validation.provider.DataScopeProvider;
import jakarta.validation.Validator;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.NoUniqueBeanDefinitionException;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 使用 Boot 的 Validator 测试真实约束，避免只验证 Bean 存在。 */
class Ddd4jDataScopeAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class,
                    Ddd4jDataScopeAutoConfiguration.class));

    @Test
    void permissionValidationShouldNotRequireTheFullValidationLibrary() {
        assertThatThrownBy(() -> Class.forName("io.github.easy4j.validation.constraints.Regexp"))
                .isInstanceOf(ClassNotFoundException.class);
        assertThatThrownBy(() -> Class.forName("org.apache.oro.text.regex.Perl5Compiler"))
                .isInstanceOf(ClassNotFoundException.class);
    }

    @Test
    void missingProviderNeverGrantsAccess() {
        runner.run(context -> {
            assertThat(context).doesNotHaveBean(DataScopeProvider.class);
            assertThatThrownBy(() -> context.getBean(Validator.class).validate(new Request("order-1")))
                    .hasRootCauseInstanceOf(NoSuchBeanDefinitionException.class);
        });
    }

    @Test
    void ambiguousPoliciesFailClosed() {
        runner.withBean("allow", DataScopeProvider.class, () -> (type, value) -> true)
                .withBean("deny", DataScopeProvider.class, () -> (type, value) -> false)
                .run(context -> assertThatThrownBy(() -> context.getBean(Validator.class)
                        .validate(new Request("order-1"))).hasRootCauseInstanceOf(NoUniqueBeanDefinitionException.class));
    }

    @Test
    void shouldStayOffWhenExplicitlyDisabled() {
        runner.withPropertyValues("ddd4j.datascope.enabled=false")
                .withBean(DataScopeProvider.class, () -> (type, value) -> false)
                .run(context -> {
                    assertThat(context).doesNotHaveBean(RequiresDataPermissionsValidator.class);
                    assertThat(context.getBean(Validator.class).validate(new Request("order-1"))).hasSize(1);
                });
    }

    @Test
    void customProviderShouldTakePrecedence() {
        DataScopeProvider policy = (type, value) -> "order".equals(type) && "order-1".equals(value);
        runner.withBean(DataScopeProvider.class, () -> policy).run(context -> {
            assertThat(context.getBean(DataScopeProvider.class)).isSameAs(policy);
            assertThat(context.getBean(RequiresDataPermissionsValidator.class))
                    .isNotSameAs(context.getBean(RequiresDataPermissionsValidator.class));
            Validator validator = context.getBean(Validator.class);
            assertThat(validator.validate(new Request("order-1"))).isEmpty();
            assertThat(validator.validate(new Request("order-2")))
                    .extracting(violation -> violation.getMessage()).containsExactly("订单不可见");
            assertThat(validator.validate(new Request(""))).hasSize(2);
        });
    }

    @Test
    void dataTypesStayIsolatedAndNullValuesAreDenied() {
        runner.withBean(DataScopeProvider.class, () -> (type, value) -> "order".equals(type))
                .run(context -> {
                    Validator validator = context.getBean(Validator.class);
                    assertThat(validator.validate(new ScopedRequest("42")))
                            .extracting(violation -> violation.getPropertyPath().toString())
                            .containsExactly("invoice");
                    assertThat(validator.validate(new ScopedRequest(null)))
                            .extracting(violation -> violation.getPropertyPath().toString())
                            .containsExactlyInAnyOrder("order", "invoice");
                });
    }

    @Test
    void primaryPolicyResolvesMultipleProviders() {
        runner.withBean("fallback", DataScopeProvider.class, () -> (type, value) -> true)
                .withBean("primaryPolicy", DataScopeProvider.class, () -> (type, value) -> "order-1".equals(value),
                        definition -> definition.setPrimary(true))
                .run(context -> {
                    assertThat(context).hasSingleBean(RequiresDataPermissionsValidator.class);
                    Validator validator = context.getBean(Validator.class);
                    assertThat(validator.validate(new Request("order-1"))).isEmpty();
                    assertThat(validator.validate(new Request("order-2"))).hasSize(1);
                });
    }

    private static class ScopedRequest {
        @RequiresDataPermissions(dataType = "order")
        private final String order;

        @RequiresDataPermissions(dataType = "invoice")
        private final String invoice;

        ScopedRequest(String value) {
            this.order = value;
            this.invoice = value;
        }
    }

    private static class Request {
        @NotBlank
        @RequiresDataPermissions(dataType = "order", message = "订单不可见")
        private final String order;

        Request(String order) {
            this.order = order;
        }
    }
}
