package io.ddd4j.boot.sample.catalog;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

class CatalogCqrsApplicationTest extends CatalogServerFixture {
    @ParameterizedTest
    @ValueSource(strings = {"mybatis", "jpa", "mybatisplus"})
    void writesAndProjectsWithinTenant(String adapter) {
        try (ConfigurableApplicationContext context = application(CatalogCqrsApplication.class, adapter, "local").run()) {
            int port = ((WebServerApplicationContext) context).getWebServer().getPort();
            CatalogRequests http = new CatalogRequests(port);
            http.verifyTransactions(adapter);
            http.verifyProjection(adapter);
        }
    }
}
