package io.ddd4j.boot.sample.web.controller;

import io.ddd4j.boot.sample.service.MQProducerService;
import io.ddd4j.boot.sample.web.dto.MessageDTO;
import io.ddd4j.core.api.R;
import org.apache.rocketmq.client.producer.SendResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** RocketMQ消息发送接口。 */
@RestController
@RequestMapping("/rocketmq")
public class RocketMQController {

    @Autowired
    private MQProducerService mqProducerService;

    /** 发送示例消息。 */
    @GetMapping("/send")
    public void send() {
        MessageDTO message = new MessageDTO();
        mqProducerService.send(message);
    }

    /** {@return 带标签消息的发送结果} */
    @GetMapping("/sendTag")
    public R<SendResult> sendTag() {
        SendResult sendResult = mqProducerService.sendTagMsg("带有tag的字符消息");
        return R.success(sendResult);
    }

}
