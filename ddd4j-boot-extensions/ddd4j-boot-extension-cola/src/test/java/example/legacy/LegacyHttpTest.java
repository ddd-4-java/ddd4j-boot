package example.legacy;

import com.alibaba.cola.exception.BizException;
import com.alibaba.cola.exception.SysException;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** 用框架包之外的真实宿主验证 Advice 的发现和旧响应协议。 */
class LegacyHttpTest {
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @Import(Endpoint.class)
    static class Host {
    }

    @RestController
    static class Endpoint {
        @GetMapping("/reject")
        public String reject() {
            throw new BizException("DECLINED", "拒绝");
        }

        @GetMapping("/system")
        public String system() {
            throw new SysException("STORE", "存储异常");
        }
    }

    @Test
    void registersAdviceOutsideFrameworkPackage() throws Exception {
        try (ConfigurableApplicationContext host = new SpringApplicationBuilder(Host.class)
                .run("--server.port=0", "--server.address=127.0.0.1")) {
            int port = ((WebServerApplicationContext) host).getWebServer().getPort();
            assertThat(request(port, "/reject")).contains("\"code\":1", "拒绝");
            assertThat(request(port, "/system")).contains("\"code\":500", "COLA: 存储异常");
        }
    }

    private String request(int port, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).build();
        HttpResponse<String> result = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertThat(result.statusCode()).isEqualTo(200);
        return result.body();
    }
}
