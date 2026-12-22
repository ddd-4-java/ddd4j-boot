package io.ddd4j.boot.sample;

import io.ddd4j.boot.sample.setup.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.http.codec.CodecsAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.web.reactive.HttpHandlerAutoConfiguration;
import org.springframework.boot.autoconfigure.web.reactive.ReactiveWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.reactive.WebFluxAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.reactive.context.ReactiveWebServerApplicationContext;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.WebFilterChain;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 用示例实际注册的过滤链验证公开路径和未授权路径。 */
class SecurityConfigCompatibilityTest {

    @Test
    void keepsTheActuatorRuleAndDeniesUnmatchedRequests() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(SecurityConfig.class)) {
            WebFilterChainProxy security = context.getBean(WebFilterChainProxy.class);
            WebFilterChain endpoint = exchange -> {
                exchange.getResponse().setStatusCode(HttpStatus.NO_CONTENT);
                return exchange.getResponse().setComplete();
            };
            Duration timeout = Duration.ofSeconds(5);
            MockServerWebExchange health = MockServerWebExchange.from(MockServerHttpRequest.get("/actuator/health"));
            security.filter(health, endpoint).block(timeout);
            assertEquals(HttpStatus.NO_CONTENT, health.getResponse().getStatusCode());

            MockServerWebExchange anonymous = MockServerWebExchange.from(MockServerHttpRequest.get("/private"));
            security.filter(anonymous, endpoint).block(timeout);
            assertEquals(HttpStatus.UNAUTHORIZED, anonymous.getResponse().getStatusCode());

            MockServerWebExchange member = MockServerWebExchange.from(MockServerHttpRequest.get("/private"));
            UsernamePasswordAuthenticationToken user = new UsernamePasswordAuthenticationToken(
                    "member", null, AuthorityUtils.createAuthorityList("ROLE_USER"));
            security.filter(member, endpoint)
                    .contextWrite(ReactiveSecurityContextHolder.withAuthentication(user)).block(timeout);
            assertEquals(HttpStatus.FORBIDDEN, member.getResponse().getStatusCode());
        }
    }

    // 仅加载 WebFlux 和安全配置，避免执行示例的 MongoDB 初始化任务。
    @Configuration
    @Import({SecurityConfig.class, Routes.class})
    @ImportAutoConfiguration({ReactiveWebServerFactoryAutoConfiguration.class,
            WebFluxAutoConfiguration.class, HttpHandlerAutoConfiguration.class,
            CodecsAutoConfiguration.class, JacksonAutoConfiguration.class})
    static class Server {
    }

    @RestController
    static class Routes {
        @GetMapping({"/actuator/health", "/private"})
        public String endpoint() {
            return "ok";
        }
    }

    private static void check(int port, String path, int expected) throws IOException {
        HttpURLConnection connection = (HttpURLConnection)
                new URL("http://127.0.0.1:" + port + path).openConnection();
        try {
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(8000);
            int status = connection.getResponseCode();
            assertEquals(expected, status);
        } finally {
            connection.disconnect();
        }
    }

    @Test
    void checksTheSecurityFilterOverHttp() throws IOException {
        try (ReactiveWebServerApplicationContext app = (ReactiveWebServerApplicationContext)
                new SpringApplicationBuilder(Server.class)
                        .web(WebApplicationType.REACTIVE).run("--spring.config.name=isolated-smoke",
                                "--server.port=0", "--server.address=127.0.0.1", "--spring.application.name=isolated-smoke")) {
            int port = app.getWebServer().getPort();
            check(port, "/actuator/health", 200);
            check(port, "/private", 401);
        }
    }
}
