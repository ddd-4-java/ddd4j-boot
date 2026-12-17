package io.ddd4j.boot.sample;

import org.dromara.sms4j.tencent.config.TencentConfig;
import org.dromara.sms4j.tencent.utils.TencentUtils;
import org.junit.jupiter.api.Test;

import javax.activation.MimeType;
import javax.xml.bind.DatatypeConverter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 保留 SMS4J 使用的 javax API，按固定请求离线复核签名，不连接外部短信服务。 */
class SmsSigningCompatibilityTest {

    @Test
    void signsTheSameTencentRequestWithTheLegacyApi() throws Exception {
        TencentConfig config = new TencentConfig();
        config.setAccessKeyId("unit");
        config.setAccessKeySecret("fixture");
        config.setSdkAppId("10000");
        config.setSignature("Test");
        String signed = TencentUtils.generateSignature(config, "42", new String[]{"00000000"},
                new String[]{"1234"}, "1700000000");
        assertTrue(signed.endsWith("Signature=ac59b32b8216515e0aa7caf16c06125de8f4f5f7ff29aeffd78b7d7792fe829d"));
        assertEquals("00FF", DatatypeConverter.printHexBinary(new byte[]{0, -1}));
        assertEquals("application/json", new MimeType("application/json; charset=utf-8").getBaseType());
    }
}
