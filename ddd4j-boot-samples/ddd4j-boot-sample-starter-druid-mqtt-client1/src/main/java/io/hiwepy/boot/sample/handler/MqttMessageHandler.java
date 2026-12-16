package io.hiwepy.boot.sample.handler;

import lombok.extern.slf4j.Slf4j;
import org.springframework.integration.annotation.MessageEndpoint;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.messaging.Message;

/** MQTT入站消息处理器。 */
@MessageEndpoint
@Slf4j
public class MqttMessageHandler {

    /**
     * 处理入站消息。
     * @param message 消息内容
     */
    @ServiceActivator(inputChannel = "mqttInputChannel")
    public void handleMessage(Message<?> message) {
        log.info("Received message: {}", message.getPayload());
        // 在这里处理接收到的消息
    }
}
