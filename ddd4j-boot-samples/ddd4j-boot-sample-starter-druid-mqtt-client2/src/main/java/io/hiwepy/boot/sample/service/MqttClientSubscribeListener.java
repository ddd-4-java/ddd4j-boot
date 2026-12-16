package io.hiwepy.boot.sample.service;

import lombok.extern.slf4j.Slf4j;
import org.dromara.mica.mqtt.codec.MqttQoS;
import org.dromara.mica.mqtt.core.annotation.MqttClientSubscribe;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/** MQTT订阅消息处理器。 */
@Service
@Slf4j
public class MqttClientSubscribeListener {

    /**
     * 接收至多一次投递的订阅消息。
     * @param topic 消息主题
     * @param payload 消息载荷
     */
    @MqttClientSubscribe("/test/#")
    public void subQos0(String topic, byte[] payload) {
        log.info("subQos0 topic:{} payload:{}", topic, new String(payload, StandardCharsets.UTF_8));
    }

    /**
     * 接收至少一次投递的订阅消息。
     * @param topic 消息主题
     * @param payload 消息载荷
     */
    @MqttClientSubscribe(value = "/qos1/#", qos = MqttQoS.QOS1)
    public void subQos1(String topic, byte[] payload) {
        log.info("subQos1 topic:{} payload:{}", topic, new String(payload, StandardCharsets.UTF_8));
    }

    /**
     * 处理设备注册主题消息。
     * @param topic 消息主题
     * @param payload 消息载荷
     */
    @MqttClientSubscribe("/sys/${productKey}/${deviceName}/thing/sub/register")
    public void thingSubRegister(String topic, byte[] payload) {
        // 1.3.8 开始支持，@MqttClientSubscribe 注解支持 ${} 变量替换，会默认替换成 +
        // 注意：mica-mqtt 会先从 Spring boot 配置中替换参数 ${}，如果存在配置会优先被替换。
        log.info("topic:{} payload:{}", topic, new String(payload, StandardCharsets.UTF_8));
    }

}
