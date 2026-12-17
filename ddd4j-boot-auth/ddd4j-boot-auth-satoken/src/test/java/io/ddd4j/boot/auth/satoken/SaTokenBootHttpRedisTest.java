package io.ddd4j.boot.auth.satoken;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.dao.SaTokenDao;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.ddd4j.core.util.SubjectKit;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.testcontainers.containers.GenericContainer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SaTokenBootHttpRedisTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "ddd4j.auth.satoken.enabled=true",
        "ddd4j.auth.satoken.annotation-interceptor-enabled=true",
        "ddd4j.auth.satoken.token-namespace=boot-http-orders",
        "ddd4j.auth.satoken.login-type=customer",
        "ddd4j.auth.satoken.token-ttl-seconds=180",
        "ddd4j.auth.satoken.active-timeout-seconds=90",
        "ddd4j.auth.satoken.authentication-mode=jwt-simple",
        "ddd4j.auth.satoken.jwt-secret-key=local-test-signing-secret-over-32-bytes",
        "ddd4j.auth.satoken.jwt-issuer=orders",
        "ddd4j.auth.satoken.jwt-audience=web",
        "sa-token.is-read-cookie=false",
        "sa-token.token-prefix=Bearer",
        "sa-token.is-print=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class SaTokenBootHttpRedisTest {

    private static final String TOKEN_HEADER = "boot-http-orders-token";
    private static final String KEY_PREFIX = TOKEN_HEADER + ":customer:";

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private StringRedisTemplate redis;

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private static final GenericContainer<?> REDIS =
            new GenericContainer<>("redis:7.2-alpine").withExposedPorts(6379);

    private static SaTokenDao previousDao;

    @DynamicPropertySource
    static void redisProperties(DynamicPropertyRegistry registry) {
        // 原生 Starter 会将本容器的 Redis DAO 注册到进程级 SaManager。
        previousDao = SaManager.getSaTokenDao();
        Integer port = Integer.getInteger("ddd4j.test.redis.port");
        if (Objects.nonNull(port)) {
            registry.add("spring.data.redis.host", () -> "127.0.0.1");
            registry.add("spring.data.redis.port", () -> port);
            return;
        }
        REDIS.start();
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    }

    @AfterAll
    static void stopOwnedRedis(@Autowired SaTokenDao redisDao) {
        try {
            // DirtiesContext 只关闭 Spring 容器。不要让后续登录访问已销毁的连接工厂。
            if (SaManager.getSaTokenDao() == redisDao) {
                SaManager.setSaTokenDao(previousDao);
                assertThat(SaManager.getSaTokenDao()).isSameAs(previousDao);
            }
        } finally {
            previousDao = null;
            if (REDIS.isRunning()) {
                REDIS.stop();
            }
        }
    }

    @Test
    void uncredentialedAnnotationAndRefreshReturnUnauthorized() throws Exception {
        assertThat(request("GET", "/orders", null).statusCode()).isEqualTo(401);
        assertThat(request("POST", "/refresh", null).statusCode()).isEqualTo(401);
    }

    @Test
    void jwtLoginPermissionRefreshAndRevocationUseRedis() throws Exception {
        HttpResponse<String> login = request("POST", "/login", null);
        assertThat(login.statusCode()).isEqualTo(200);
        String token = json(login).path("token").asText();
        assertThat(token.split("[.]")).hasSize(3);
        String mapping = KEY_PREFIX + "token:" + token;
        String account = KEY_PREFIX + "session:42";
        String active = KEY_PREFIX + "last-active:" + token;
        String tokenSession = KEY_PREFIX + "token-session:" + token;
        assertThat(redis.opsForValue().get(mapping)).isEqualTo("42");
        assertThat(redis.hasKey(tokenSession)).isTrue();
        assertThat(redis.getExpire(mapping)).isBetween(40L, 45L);

        assertThat(request("GET", "/orders", token).statusCode()).isEqualTo(200);
        assertThat(request("GET", "/role", token).statusCode()).isEqualTo(200);
        HttpResponse<String> forbidden = request("GET", "/restricted", token);
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(json(forbidden).hasNonNull("code")).isTrue();
        assertThat(request("GET", "/restricted-role", token).statusCode()).isEqualTo(403);

        String lastActive = redis.opsForValue().get(active);
        assertThat(lastActive).isNotBlank();
        HttpResponse<String> renewed = request("POST", "/refresh", token);
        assertThat(renewed.statusCode()).isEqualTo(200);
        assertThat(json(renewed).path("token").asText()).isEqualTo(token);
        assertThat(redis.opsForValue().get(active)).isEqualTo(lastActive);
        for (String key : List.of(mapping, account, active, tokenSession)) {
            assertThat(redis.getExpire(key)).as(key).isBetween(175L, 180L);
        }

        assertThat(request("POST", "/logout", token).statusCode()).isEqualTo(200);
        assertThat(redis.countExistingKeys(List.of(mapping, account, active, tokenSession))).isZero();
        HttpResponse<String> revoked = request("GET", "/orders", token);
        assertThat(revoked.statusCode()).isEqualTo(401);
        assertThat(revoked.body()).doesNotContain(token);
        assertThat(request("POST", "/refresh", token).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> request(String method, String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10)).method(method, HttpRequest.BodyPublishers.noBody());
        if (token != null) {
            builder.header(TOKEN_HEADER, "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return mapper.readTree(response.body());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    static class TestApplication {

        @Bean
        Endpoints endpoints() {
            return new Endpoints();
        }

        @Bean
        SubjectDataProvider testPermissions() {
            return new SubjectDataProvider() {
                @Override
                public List<String> getPermissionList(AuthPrincipal principal) {
                    return "tester".equals(principal.getUserId()) ? List.of("orders:read") : List.of();
                }

                @Override
                public List<String> getRoleList(AuthPrincipal principal) {
                    return "tester".equals(principal.getUserId()) ? List.of("reader") : List.of();
                }
            };
        }
    }

    @RestController
    static class Endpoints {

        @PostMapping("/login")
        Map<String, String> login() {
            AuthRequest request = AuthRequest.of("42").setTimeout(45)
                    .setPrincipal(new AuthPrincipal().setLoginId("42").setUserId("tester"));
            request.getSessionConfig().setCreateTokenSessionNow(true);
            return Map.of("token", SubjectKit.getSubject().login(request));
        }

        @SaCheckPermission("orders:read")
        @GetMapping("/orders")
        String orders() {
            return "orders";
        }

        @SaCheckRole("reader")
        @GetMapping("/role")
        String role() {
            return "role";
        }

        @SaCheckPermission("orders:write")
        @GetMapping("/restricted")
        String restricted() {
            return "restricted";
        }

        @SaCheckRole("manager")
        @GetMapping("/restricted-role")
        String restrictedRole() {
            return "restricted";
        }

        @PostMapping("/refresh")
        Map<String, String> refresh() {
            return Map.of("token", SubjectKit.refresh());
        }

        @SaCheckLogin
        @PostMapping("/logout")
        String logout() {
            SubjectKit.logout();
            return "ok";
        }
    }
}
