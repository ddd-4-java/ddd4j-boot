package io.ddd4j.boot.catchlog;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/** 服务调用日志选项。请求和响应日志只输出类型，不读取载荷。 */
@Getter
@Setter
@ConfigurationProperties("ddd4j.catchlog")
public class CatchLogProperties {
    private boolean enabled = true;
    private boolean logRequest;
    private boolean logResponse;
    private boolean logDuration = true;
    private boolean logException = true;
    private Duration slowThreshold = Duration.ofSeconds(1);
}
