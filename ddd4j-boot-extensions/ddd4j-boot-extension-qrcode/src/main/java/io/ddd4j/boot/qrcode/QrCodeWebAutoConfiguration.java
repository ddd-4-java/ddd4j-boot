package io.ddd4j.boot.qrcode;

import io.ddd4j.extension.qrcode.QrCodeService;
import org.springframework.boot.autoconfigure.AutoConfigureAfter;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.RestController;

/**
 * Opt-in servlet HTTP endpoints for QR code rendering and decoding.
 */
@Configuration(proxyBeanMethods = false)
@AutoConfigureAfter(Ddd4jQrCodeBootAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(RestController.class)
@ConditionalOnProperty(prefix = QrCodeProperties.PREFIX + ".web", name = "enabled", havingValue = "true")
public class QrCodeWebAutoConfiguration {

    /**
     * @param service 二维码服务
     * @param properties 已绑定的配置属性
     * @return 采用当前请求限制的二维码控制器
     */
    @Bean
    public QrCodeController qrCodeController(QrCodeService service, QrCodeProperties properties) {
        return new QrCodeController(service, properties);
    }

    /** @return 二维码接口的异常处理器 */
    @Bean
    public QrCodeExceptionHandler qrCodeExceptionHandler() {
        return new QrCodeExceptionHandler();
    }
}
