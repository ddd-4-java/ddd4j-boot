package io.ddd4j.boot.qrcode;

import io.ddd4j.extension.qrcode.DefaultQrCodeService;
import io.ddd4j.extension.qrcode.QrCodeService;
import io.ddd4j.extension.qrcode.resource.QrCodeResourceResolver;
import io.ddd4j.extension.qrcode.template.InMemoryQrCodeTemplateRegistry;
import io.ddd4j.extension.qrcode.template.QrCodeTemplateRegistry;
import io.ddd4j.extension.qrcode.template.QrCodeTemplateBinder;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ResourceLoader;

/**
 * Spring Boot assembly for the framework-neutral QR code application service.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(QrCodeService.class)
@ConditionalOnProperty(prefix = QrCodeProperties.PREFIX, name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(QrCodeProperties.class)
public class Ddd4jQrCodeBootAutoConfiguration {

    /**
     * @param properties 已绑定的配置属性
     * @return 使用当前并发和批量限制的二维码服务
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(QrCodeService.class)
    public DefaultQrCodeService qrCodeService(QrCodeProperties properties) {
        // 上游 DefaultQrCodeService 仅提供 (int concurrency, int maxBatchSize) 构造
        return new DefaultQrCodeService(properties.getConcurrency(), properties.getMaxBatchSize());
    }

    /** @return 二维码模板注册表 */
    @Bean
    @ConditionalOnMissingBean(QrCodeTemplateRegistry.class)
    public QrCodeTemplateRegistry qrCodeTemplateRegistry() {
        return new InMemoryQrCodeTemplateRegistry();
    }

    /** @return 向模板填充数据的绑定器 */
    @Bean
    @ConditionalOnMissingBean(QrCodeTemplateBinder.class)
    public QrCodeTemplateBinder qrCodeTemplateBinder() {
        return new QrCodeTemplateBinder();
    }

    /**
     * @param resourceLoader 定位图片的资源加载器
     * @return 基于Spring资源加载器的图片解析器
     */
    @Bean
    @ConditionalOnMissingBean(QrCodeResourceResolver.class)
    public QrCodeResourceResolver qrCodeResourceResolver(ResourceLoader resourceLoader) {
        return new SpringResourceQrCodeResolver(resourceLoader);
    }
}
