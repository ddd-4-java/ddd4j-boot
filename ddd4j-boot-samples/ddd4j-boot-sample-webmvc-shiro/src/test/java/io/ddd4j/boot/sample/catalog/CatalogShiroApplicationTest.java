package io.ddd4j.boot.sample.catalog;

import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogShiroApplicationTest extends CatalogServerFixture {
    @Test
    void enforcesMembershipAndRevocation() {
        verifyAuthentication(CatalogShiroApplication.class, "shiro");
    }

    @Test
    void rejectsMismatchedProvider() {
        Throwable failure = assertThrows(RuntimeException.class, () -> {
            try (ConfigurableApplicationContext ignored = application(CatalogShiroApplication.class, "mybatis", "local")
                    .initializers(app -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(app,
                            "catalog.reader-password=" + UUID.randomUUID(),
                            "catalog.writer-password=" + UUID.randomUUID())).run()) {
                throw new AssertionError("鉴权入口不能切换为本地匿名模式");
            }
        });
        while (Objects.nonNull(failure.getCause())) {
            failure = failure.getCause();
        }
        assertTrue(failure instanceof IllegalArgumentException && failure.getMessage().contains("catalog.auth"));
    }
}
