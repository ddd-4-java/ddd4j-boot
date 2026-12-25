package io.hiwepy.boot.sample.web.controller;

import io.hiwepy.boot.sample.service.MqttPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** MQTT消息发送接口。 */
@RestController
@RequestMapping("/mqtt")
public class MqttController {

    @Autowired
    private MqttPublisher mqttPublisher;

    /**
     * 发送示例消息。
     * @param message 消息内容
     */
    @GetMapping("/send")
    public void send(String message) {
        mqttPublisher.publishMessage("/sensor/data", message);
    }

}