package io.ddd4j.boot.sample.layered.infrastructure.persistence;

import io.ddd4j.boot.sample.layered.SampleLayeredApplication;
import io.ddd4j.boot.sample.layered.domain.model.User;
import io.ddd4j.boot.sample.layered.domain.model.UserQuery;
import io.ddd4j.boot.sample.layered.interfaces.UserController;
import io.ddd4j.core.ddd.repository.RepositoryRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** 用示例建表脚本和真实 MyBatis-Plus 映射验证用户的充血读写。 */
class UserRepositoryImplTest {

    @Test
    void registersAndReloadsUsersThroughTheSpringMapper() {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(SampleLayeredApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.datasource.driver-class-name=org.h2.Driver",
                        "--spring.datasource.username=", "--spring.datasource.password=",
                        "--mybatis-plus.configuration.log-impl=org.apache.ibatis.logging.nologging.NoLoggingImpl",
                        "--spring.datasource.url=jdbc:h2:mem:layered;MODE=MySQL")) {
            assertEquals("sample-layered", context.getEnvironment().getProperty("spring.application.name"));
            new ResourceDatabasePopulator(new ClassPathResource("db/V1_0__sample_user.sql"))
                    .execute(context.getBean(DataSource.class));
            assertEquals(0, context.getBeanNamesForType(User.class).length);
            UserController users = context.getBean(UserController.class);
            UserController.RegisterRequest registration = new UserController.RegisterRequest();
            registration.setPhone("test-001");
            registration.setNickname("初始昵称");
            User created = users.register(registration).getData();
            assertNotNull(created.id());
            assertEquals(created.id(), users.getByPhone("test-001").getData().id());
            assertNull(new UserQuery().setPhone("missing").first());

            UserController.RenameRequest rename = new UserController.RenameRequest();
            rename.setNickname("更新昵称");
            users.rename(created.id(), rename);
            users.disable(created.id());
            User persisted = new UserQuery().setId(created.id()).one();
            assertEquals("更新昵称", persisted.getNickname());
            assertEquals(Integer.valueOf(0), persisted.getStatus());

            User missing = new User("test-002", "不存在的用户");
            missing.setId("missing");
            assertNull(missing.update());
            assertNull(new UserQuery().setPhone("test-002").first());
        } finally {
            RepositoryRegistry.unregister(User.class);
            RepositoryRegistry.unregisterQuery(UserQuery.class);
        }
    }
}
