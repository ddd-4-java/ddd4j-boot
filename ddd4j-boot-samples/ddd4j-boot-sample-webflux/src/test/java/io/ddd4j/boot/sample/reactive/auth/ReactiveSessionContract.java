package io.ddd4j.boot.sample.reactive.auth;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.test.context.support.TestPropertySourceUtils;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.http.MediaType.APPLICATION_JSON;

/** 两个会话实现共用真实 HTTP 契约。故意不提供可连接的数据库，验证拒绝发生在进入交易之前。 */
public abstract class ReactiveSessionContract {
    private final Class<?> application;
    private final String header;
    private final String prefix;
    private final String reader = UUID.randomUUID().toString();
    private final String writer = UUID.randomUUID().toString();

    protected ReactiveSessionContract(Class<?> application, String header, String prefix) {
        this.application = application;
        this.header = header;
        this.prefix = prefix;
    }

    private SpringApplicationBuilder server() {
        return new SpringApplicationBuilder(application)
                .initializers(app -> TestPropertySourceUtils.addInlinedPropertiesToEnvironment(app,
                        "server.port=0", "spring.r2dbc.url=r2dbc:mysql://127.0.0.1:1/catalog",
                        "spring.r2dbc.pool.initial-size=0", "spring.r2dbc.username=demo",
                        "spring.r2dbc.password=" + UUID.randomUUID(),
                        "catalog.reader-password=" + reader, "catalog.writer-password=" + writer));
    }

    @Test
    protected void rejectsMismatchedProvider() {
        RuntimeException failure = assertThrows(RuntimeException.class, () -> {
            try (ConfigurableApplicationContext ignored = server().run("--catalog.auth=local")) {
                // 启动意外成功时仍需关闭上下文。
            }
        });
        Throwable cause = failure;
        while (Objects.nonNull(cause.getCause())) {
            cause = cause.getCause();
        }
        assertTrue(cause instanceof IllegalArgumentException && cause.getMessage().contains("catalog.auth"));
    }

    @Test
    protected void enforcesMembershipAndRevocation() throws Exception {
        try (ConfigurableApplicationContext context = server().run()) {
            String address = "http://127.0.0.1:" + context.getEnvironment().getRequiredProperty("local.server.port");
            WebTestClient http = WebTestClient.bindToServer().baseUrl(address).build();
            String path = "/api/goods/SECURE";
            http.get().uri(path).header("X-Tenant-Id", "shop-a").exchange().expectStatus().isUnauthorized();
            http.post().uri("/auth/login").body(BodyInserters.fromFormData("username", "writer")
                    .with("password", reader)).exchange().expectStatus().isUnauthorized();
            String read = login(http, "alice", reader);
            String write = login(http, "writer", writer);
            http.post().uri(path).header(header, read).header("X-Tenant-Id", "shop-a")
                    .contentType(APPLICATION_JSON).bodyValue("{}").exchange().expectStatus().isForbidden();
            http.get().uri(path).header(header, write).header("X-Tenant-Id", "other")
                    .exchange().expectStatus().isForbidden();
            http.get().uri(path).header(header, write).header("X-Tenant-Id", "shop-a", "other")
                    .exchange().expectStatus().isForbidden();
            http.get().uri(path).header(header, read, write).header("X-Tenant-Id", "shop-a")
                    .exchange().expectStatus().isUnauthorized();
            http.post().uri("/api/orders/O/cancel").header(header, write).header("X-Tenant-Id", "shop-a")
                    .exchange().expectStatus().isForbidden();

            WebClient client = WebClient.create(address);
            Long verified = Flux.range(0, 16).flatMap(index -> {
                boolean reading = index % 2 == 0;
                return client.get().uri("/auth/me").header(header, reading ? read : write).retrieve()
                        .bodyToMono(Map.class).map(response -> {
                            Map<?, ?> member = (Map<?, ?>) response.get("data");
                            assertEquals(reading ? "alice" : "writer", member.get("loginId"));
                            assertEquals("shop-a", member.get("tenantId"));
                            return index;
                        });
            }, 4).count().toFuture().get(20, TimeUnit.SECONDS);
            assertEquals(16L, verified.longValue());
            http.post().uri("/auth/logout").header(header, write).exchange().expectStatus().isOk();
            http.get().uri(path).header(header, write).header("X-Tenant-Id", "shop-a")
                    .exchange().expectStatus().isUnauthorized();
            http.get().uri("/auth/me").header(header, read).exchange().expectStatus().isOk()
                    .expectBody().jsonPath("$.data.loginId").isEqualTo("alice");
        }
    }

    private String login(WebTestClient http, String user, String password) {
        Map<?, ?> response = http.post().uri("/auth/login").body(BodyInserters.fromFormData("username", user)
                .with("password", password)).exchange().expectStatus().isOk().expectBody(Map.class)
                .returnResult().getResponseBody();
        Map<?, ?> data = (Map<?, ?>) Objects.requireNonNull(response).get("data");
        String token = (String) data.get("token");
        assertFalse(token.trim().isEmpty());
        return prefix + token;
    }
}
