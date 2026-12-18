package io.ddd4j.boot.data.datascope;

import cn.dev33.satoken.SaManager;
import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.dao.SaTokenDao;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.MybatisSqlSessionFactoryBuilder;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.ddd4j.auth.satoken.subject.SaTokenDataAccessAudit;
import io.ddd4j.core.auth.AuthPrincipal;
import io.ddd4j.core.auth.AuthRequest;
import io.ddd4j.core.constant.AuthConstants;
import io.ddd4j.core.constant.ContextConstants;
import io.ddd4j.core.context.ThreadContext;
import io.ddd4j.core.util.SubjectKit;
import io.ddd4j.core.subject.SubjectDataProvider;
import io.github.easy4j.validation.provider.DataScopeProvider;
import io.github.easy4j.validation.constraints.RequiresDataPermissions;
import jakarta.validation.Valid;
import lombok.Getter;
import lombok.Setter;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterAll;
import org.testcontainers.containers.GenericContainer;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = SaTokenDataScopeHttpRedisTest.TestApplication.class,
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "ddd4j.auth.satoken.enabled=true",
        "ddd4j.auth.satoken.annotation-interceptor-enabled=true",
        "ddd4j.auth.satoken.data-context-enabled=true",
        "ddd4j.auth.satoken.token-namespace=scope-http",
        "ddd4j.auth.satoken.token-ttl-seconds=120",
        "sa-token.is-read-cookie=false",
        "sa-token.token-prefix=Bearer",
        "sa-token.is-print=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@ExtendWith(OutputCaptureExtension.class)
class SaTokenDataScopeHttpRedisTest {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(20);

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper mapper;

    @Autowired
    private AuditEvents events;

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
    void crossTenantAndCrossAppTargetsCannotReachTheData(CapturedOutput audit) throws Exception {
        String token = login("one");
        assertThat(get("/orders/t1/shop/u1", token, Map.of()).body()).contains("tenant-one-order");
        HttpResponse<String> forbidden = get("/orders/t2/shop/u1", token,
                Map.of("X-Tenant-Id", "t2", "X-App-Id", "shop", "X-User-Id", "u1"));
        assertThat(forbidden.statusCode()).isEqualTo(403);
        assertThat(mapper.readTree(forbidden.body()).hasNonNull("code")).isTrue();
        assertThat(get("/orders/t2/shop/u1", token, Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/orders/t1/admin/u1", token, Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/orders/t1/shop/u2", token, Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/orders/t1/shop/u1", token, Map.of("X-App-Id", "admin")).statusCode()).isEqualTo(403);
        assertThat(get("/orders/t1/shop/u1", token, Map.of("X-User-Id", "u2")).statusCode()).isEqualTo(403);
        assertThat(audit.getOut()).contains("status=403 tenantId=t1 appId=shop userId=u1")
                .doesNotContain(token, "private-profile-canary");
        assertThat(events.received).anySatisfy(event -> {
            assertThat(event.getStatus()).isEqualTo(403);
            assertThat(event.getIdentity().getTenantId()).isEqualTo("t1");
            assertThat(event.getIdentity().getAppId()).isEqualTo("shop");
            assertThat(event.getIdentity().getUserId()).isEqualTo("u1");
        });
    }

    @Test
    void sameLoginIdWithDifferentScopesKeepsEachTokenBoundToItsOwnScope() throws Exception {
        String one = login("one");
        String two = login("two");
        String admin = login("admin");
        assertThat(one).isNotEqualTo(two).isNotEqualTo(admin);
        assertThat(get("/orders/t1/shop/u1", one, Map.of()).body()).contains("tenant-one-order");
        assertThat(get("/orders/t2/shop/u1", two, Map.of()).body()).contains("tenant-two-order");
        assertThat(get("/orders/t1/admin/u1", admin, Map.of()).body()).contains("admin-order");
        assertThat(get("/orders/t1/admin/u1", one, Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/orders/t2/shop/u1", admin, Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/admin-role", one, Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/admin-role", admin, Map.of()).statusCode()).isEqualTo(200);
    }

    @Test
    void missingInvalidAndRevokedCredentialsCannotUseRequestHeadersAsIdentity() throws Exception {
        String path = "/orders/t1/shop/u1";
        Map<String, String> claim = Map.of("X-Tenant-Id", "t1", "X-App-Id", "shop", "X-User-Id", "u1");
        assertThat(get(path, null, claim).statusCode()).isEqualTo(401);
        assertThat(get(path, "invalid", claim).statusCode()).isEqualTo(401);
        String token = login("one");
        assertThat(post("/logout", token).statusCode()).isEqualTo(200);
        assertThat(get(path, token, claim).statusCode()).isEqualTo(401);
    }

    @Test
    void authenticatedSessionsWithoutATenantAndUnknownResourceTypesAreDenied() throws Exception {
        assertThat(get("/orders/t1/shop/u1", login("unscoped"), Map.of()).statusCode()).isEqualTo(403);
        assertThat(get("/unknown-scope", login("one"), Map.of()).statusCode()).isEqualTo(403);
    }

    @Test
    void beanValidationUsesTheSameDataScopePolicy() throws Exception {
        String token = login("one");
        assertThat(submitTenant(token, "t1").statusCode()).isEqualTo(200);
        assertThat(submitTenant(token, "t2").statusCode()).isEqualTo(400);
    }

    private HttpResponse<String> submitTenant(String token, String tenant) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/tenant-request"))
                .timeout(REQUEST_TIMEOUT).header("scope-http-token", "Bearer " + token)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(Map.of("tenant", tenant)))).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String login(String fixture) throws Exception {
        HttpResponse<String> response = post("/login/" + fixture, null);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode json = mapper.readTree(response.body());
        assertThat(json.path("token").asText()).isNotBlank();
        return json.path("token").asText();
    }

    private HttpResponse<String> get(String path, String token, Map<String, String> headers) throws Exception {
        return request("GET", path, token, headers);
    }

    private HttpResponse<String> post(String path, String token) throws Exception {
        return request("POST", path, token, Map.of());
    }

    private HttpResponse<String> request(String method, String path, String token,
                                         Map<String, String> headers) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(REQUEST_TIMEOUT).method(method, HttpRequest.BodyPublishers.noBody());
        headers.forEach(request::header);
        if (Objects.nonNull(token)) {
            request.header("scope-http-token", "Bearer " + token);
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration(excludeName = {
            "org.springframework.boot.autoconfigure.data.jpa.JpaRepositoriesAutoConfiguration",
            "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration",
            "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration"
    })
    static class TestApplication {

        @Bean
        Endpoints endpoints(DataScopeProvider scope, SqlSessionFactory sessions) {
            return new Endpoints(scope, sessions);
        }

        @Bean
        AuditEvents auditEvents() {
            return new AuditEvents();
        }

        @Bean
        SubjectDataProvider testRoles() {
            return new SubjectDataProvider() {
                @Override
                public List<String> getRoleList(AuthPrincipal principal) {
                    return "admin".equals(principal.getAppId()) ? List.of("admin") : List.of();
                }
            };
        }

        @Bean
        SqlSessionFactory testSqlSessions() throws SQLException {
            JdbcDataSource source = new JdbcDataSource();
            source.setURL("jdbc:h2:mem:scope-orders-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
            try (Connection connection = source.getConnection(); Statement statement = connection.createStatement()) {
                statement.execute("""
                        CREATE TABLE orders_scope (
                          id INT PRIMARY KEY COMMENT '测试行主键',
                          tenant_id VARCHAR(20) NOT NULL COMMENT '租户标识',
                          app_id VARCHAR(20) NOT NULL COMMENT '应用标识',
                          user_id VARCHAR(20) NOT NULL COMMENT '用户标识',
                          label VARCHAR(80) NOT NULL COMMENT '用于验证隔离的内容'
                        )
                        """);
                statement.execute("""
                        INSERT INTO orders_scope VALUES
                        (1, 't1', 'shop', 'u1', 'tenant-one-order'),
                        (2, 't2', 'shop', 'u1', 'tenant-two-order'),
                        (3, 't1', 'admin', 'u1', 'admin-order'),
                        (4, 't1', 'shop', 'u2', 'another-user-order')
                        """);
            }
            MybatisConfiguration configuration = new MybatisConfiguration(
                    new Environment("scope", new JdbcTransactionFactory(), source));
            configuration.addMapper(OrdersMapper.class);
            return new MybatisSqlSessionFactoryBuilder().build(configuration);
        }
    }

    static class AuditEvents {
        private final Queue<SaTokenDataAccessAudit> received = new ConcurrentLinkedQueue<>();

        @EventListener
        public void record(SaTokenDataAccessAudit event) {
            received.add(event);
        }
    }

    @RestController
    static class Endpoints {

        private final DataScopeProvider scope;
        private final SqlSessionFactory sessions;

        Endpoints(DataScopeProvider scope, SqlSessionFactory sessions) {
            this.scope = scope;
            this.sessions = sessions;
        }

        @PostMapping("/login/{fixture}")
        Map<String, String> login(@PathVariable String fixture) {
            String tenant = "two".equals(fixture) ? "t2" : "t1";
            AuthPrincipal principal = new AuthPrincipal().setLoginId("same-account").setUserId("u1")
                    .setAppId("admin".equals(fixture) ? "admin" : "shop");
            principal.getProfile().put("secret", "private-profile-canary");
            if (!"unscoped".equals(fixture)) {
                principal.getProfile().put(AuthConstants.FIELD_TENANT_ID, tenant);
            }
            return Map.of("token", SubjectKit.login(AuthRequest.of("same-account").setPrincipal(principal)));
        }

        @SaCheckLogin
        @GetMapping("/orders/{tenant}/{app}/{user}")
        Map<String, String> orders(@PathVariable String tenant, @PathVariable String app,
                                   @PathVariable String user) {
            if (!scope.hasPermissions("tenant", tenant) || !scope.hasPermissions("application", app)
                    || !scope.hasPermissions("user", user)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
            try (SqlSession session = sessions.openSession()) {
                OrderRow row = session.getMapper(OrdersMapper.class).selectOne(Wrappers.lambdaQuery(OrderRow.class)
                        .eq(OrderRow::getTenantId, ThreadContext.get(ContextConstants.TENANT_ID))
                        .eq(OrderRow::getAppId, ThreadContext.get(ContextConstants.APP_ID))
                        .eq(OrderRow::getUserId, ThreadContext.get(ContextConstants.USER_ID)));
                return Map.of("order", Objects.isNull(row) ? "no scoped row" : row.getLabel());
            }
        }

        @SaCheckRole("admin")
        @GetMapping("/admin-role")
        void adminRole() {
        }

        @SaCheckLogin
        @GetMapping("/unknown-scope")
        void unknownScope() {
            if (!scope.hasPermissions("custom", "t1")) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            }
        }

        @SaCheckLogin
        @PostMapping("/tenant-request")
        void tenantRequest(@Valid @RequestBody TenantRequest body) {
        }

        @SaCheckLogin
        @PostMapping("/logout")
        void logout() {
            SubjectKit.logout();
        }
    }

    @Getter
    @Setter
    static class TenantRequest {
        @RequiresDataPermissions(dataType = "tenant")
        private String tenant;
    }

    interface OrdersMapper extends BaseMapper<OrderRow> {
    }

    @Getter
    @Setter
    @TableName("orders_scope")
    public static class OrderRow {
        private Integer id;
        private String tenantId;
        private String appId;
        private String userId;
        private String label;
    }
}
