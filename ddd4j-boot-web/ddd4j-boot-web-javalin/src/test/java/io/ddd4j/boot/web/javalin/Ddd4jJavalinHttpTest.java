package io.ddd4j.boot.web.javalin;

import io.ddd4j.cache.CacheKit;
import io.ddd4j.web.core.context.WebHeaders;
import io.ddd4j.web.core.health.ReadinessEndpoint;
import io.ddd4j.web.javalin.Ddd4jJavalinWeb;
import io.javalin.Javalin;
import io.javalin.json.JavalinJackson;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 通过实际 HTTP 请求验证 Boot 装配的上游适配器与 Javalin、Jetty 的运行时兼容性。
 */
class Ddd4jJavalinHttpTest {

    private static final String CACHE = "javalin-http-test";

    @Test
    void shouldServeReadinessAndRejectAnonymousAccessToProtectedRoutes() {
        try {
            new ApplicationContextRunner()
                    .withConfiguration(AutoConfigurations.of(Ddd4jJavalinWebConfiguration.class))
                    .withPropertyValues("ddd4j.web.javalin.public-paths=" + ReadinessEndpoint.PATH,
                            "ddd4j.web.javalin.idempotency-cache-name=" + CACHE)
                    .run(context -> verifyRoutes(context.getBean(Ddd4jJavalinWeb.class)));
        } finally {
            CacheKit.unregister(CACHE);
        }
    }

    private void verifyRoutes(Ddd4jJavalinWeb adapter) throws IOException, InterruptedException {
        Javalin server = Javalin.create(config -> {
            config.startup.showJavalinBanner = false;
            config.jsonMapper(new JavalinJackson());
            adapter.configure(config);
            config.routes.get("/private", request -> request.result("protected data"));
        });
        try {
            server.start("127.0.0.1", 0);
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            URI base = URI.create("http://127.0.0.1:" + server.port());
            HttpRequest ready = HttpRequest.newBuilder(base.resolve(ReadinessEndpoint.PATH))
                    .timeout(Duration.ofSeconds(5)).header(WebHeaders.REQUEST_ID, "ready-check").build();
            HttpResponse<String> response = client.send(ready, HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.headers().firstValue(WebHeaders.REQUEST_ID)).contains("ready-check");
            assertThat(response.body()).contains("\"ready\":true");

            HttpRequest restricted = HttpRequest.newBuilder(base.resolve("/private"))
                    .timeout(Duration.ofSeconds(5)).build();
            HttpResponse<String> denied = client.send(restricted, HttpResponse.BodyHandlers.ofString());
            assertThat(denied.statusCode()).isEqualTo(401);
            assertThat(denied.body()).doesNotContain("protected data");
        } finally {
            server.stop();
        }
    }
}
