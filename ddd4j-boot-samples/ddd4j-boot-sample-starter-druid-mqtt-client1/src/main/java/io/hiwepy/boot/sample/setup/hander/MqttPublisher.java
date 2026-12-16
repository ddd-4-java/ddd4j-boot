package io.hiwepy.boot.sample.setup.hander;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

/** MQTT消息发布接口。 */
@Service
public class MqttPublisher {

    @Autowired
    private MessageChannel mqttInputChannel;

    /**
     * 将消息发送到指定主题。
     * @param topic 消息主题
     * @param message 消息内容
     */
    public void publishMessage(String topic, String message) {
        mqttInputChannel.send(MessageBuilder.withPayload(message).setHeader("mqtt_topic", topic).build());
    }

}