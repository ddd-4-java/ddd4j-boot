package io.ddd4j.boot.core;

import io.ddd4j.core.cqrs.readmodel.EventChunk;
import io.ddd4j.core.cqrs.readmodel.EventChunkReader;
import io.ddd4j.core.cqrs.readmodel.ProjectionCommitResult;
import io.ddd4j.core.cqrs.readmodel.ProjectionCommitter;
import io.ddd4j.core.cqrs.readmodel.ProjectionRunner;
import io.ddd4j.core.cqrs.readmodel.ProjectionService;
import io.ddd4j.data.event.store.jpa.JpaProjectionCommitter;
import io.ddd4j.spring.projection.SpringProjectionCommitter;
import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * durable 投影 Boot 装配的条件、覆盖和启动失败契约。
 */
class Ddd4jProjectionAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(Ddd4jProjectionAutoConfiguration.class));

    @Test
    void staysDisabledByDefault() {
        runner.withUserConfiguration(JpaProjectionInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ProjectionCommitter.class);
                    assertThat(context).doesNotHaveBean(ProjectionRunner.class);
                });
    }

    @Test
    void assemblesConditionalCommitterAndRunnerWhenEnabled() {
        enabledRunner().run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(ProjectionCommitter.class);
            assertThat(context.getBean(ProjectionCommitter.class)).isInstanceOf(SpringProjectionCommitter.class);
            assertThat(context).hasSingleBean(ProjectionRunner.class);
        });
    }

    @Test
    void doesNotCreateRunnerWithoutDurableCommitter() {
        runner.withPropertyValues("ddd4j.projection.durable.enabled=true")
                .withUserConfiguration(ProjectionInputs.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ProjectionCommitter.class);
                    assertThat(context).doesNotHaveBean(ProjectionRunner.class);
                });
    }

    @Test
    void doesNotCreateRunnerWithoutProjectionInputs() {
        runner.withPropertyValues("ddd4j.projection.durable.enabled=true")
                .withUserConfiguration(JpaOnlyInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(ProjectionCommitter.class);
                    assertThat(context).doesNotHaveBean(ProjectionRunner.class);
                });
    }

    @Test
    void userCommitterAndRunnerTakePrecedence() {
        enabledRunner().withUserConfiguration(CustomProjectionConfiguration.class)
                .run(context -> {
                    assertThat(context.getBean(ProjectionCommitter.class))
                            .isSameAs(context.getBean("customCommitter"));
                    assertThat(context.getBean(ProjectionRunner.class))
                            .isSameAs(context.getBean("customRunner"));
                });
    }

    @Test
    void missingJpaProjectionAdapterBacksOffWholeConfiguration() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader(JpaProjectionCommitter.class))
                .withConfiguration(AutoConfigurations.of(Ddd4jProjectionAutoConfiguration.class))
                .withPropertyValues("ddd4j.projection.durable.enabled=true")
                .withUserConfiguration(JpaProjectionInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ProjectionRunner.class);
                });
    }

    @Test
    void missingSpringOrmBacksOffWholeConfiguration() {
        enabledRunner().withClassLoader(new FilteredClassLoader("org.springframework.orm.jpa"))
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).doesNotHaveBean(ProjectionCommitter.class);
                    assertThat(context).doesNotHaveBean(ProjectionRunner.class);
                });
    }

    @Test
    void userBeanFailureIsNotHiddenByFallback() {
        enabledRunner().withUserConfiguration(BrokenProjectionConfiguration.class)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("invalid projection configuration");
                });
    }

    @Test
    void autoConfigurationIsRegisteredThroughBootImports() {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()))
                .contains(Ddd4jProjectionAutoConfiguration.class.getName());
    }

    @Test
    void respectsGlobalSwitch() {
        enabledRunner().withPropertyValues("ddd4j.enabled=false").run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(ProjectionCommitter.class);
            assertThat(context).doesNotHaveBean(ProjectionRunner.class);
        });
    }

    private ApplicationContextRunner enabledRunner() {
        return runner.withPropertyValues("ddd4j.projection.durable.enabled=true")
                .withUserConfiguration(JpaProjectionInfrastructure.class);
    }

    @Configuration(proxyBeanMethods = false)
    static class ProjectionInputs {
        @Bean
        ProjectionService projectionService() {
            return mock(ProjectionService.class);
        }

        @Bean
        EventChunkReader<String> eventChunkReader() {
            return (streamId, from, limit, types) -> EventChunk.empty(from);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class JpaOnlyInfrastructure {
        @Bean
        EntityManagerFactory entityManagerFactory() {
            return mock(EntityManagerFactory.class);
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return mock(PlatformTransactionManager.class);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class JpaProjectionInfrastructure extends ProjectionInputs {
        @Bean
        EntityManagerFactory entityManagerFactory() {
            return mock(EntityManagerFactory.class);
        }

        @Bean
        PlatformTransactionManager transactionManager(EntityManagerFactory entityManagerFactory) {
            return mock(PlatformTransactionManager.class);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomProjectionConfiguration {
        @Bean
        ProjectionCommitter customCommitter() {
            return (streamId, expected, next, work) -> ProjectionCommitResult.SUPERSEDED;
        }

        @Bean
        ProjectionRunner<String> customRunner(ProjectionService service, EventChunkReader<String> reader) {
            return new ProjectionRunner<>(service, reader);
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class BrokenProjectionConfiguration {
        @Bean
        ProjectionCommitter brokenCommitter() {
            throw new IllegalStateException("invalid projection configuration");
        }
    }
}
