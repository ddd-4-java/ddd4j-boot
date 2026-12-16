package io.hiwepy.boot.sample.web.controller;

import com.alibaba.fastjson2.JSON;
import io.ddd4j.core.api.R;
import io.hiwepy.boot.sample.setup.TopicConstant;
import jakarta.annotation.Resource;
import jakarta.validation.constraints.NotNull;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Kafka消息发送接口。 */
@RestController
@RequestMapping("/kafka")
public class KafkaController {

    @Resource(name = "kafkaTemplate")
    private KafkaTemplate<String, String> kafkaTemplate;
    @Resource(name = "kafkaTsTemplate")
    private KafkaTemplate<String, String> kafkaTsTemplate;

    /** {@return 消息发送结果} */
    @GetMapping("/send")
    public R<String> send() {
        kafkaTemplate.send(TopicConstant.DEMO_TOPIC, "字符消息");
        return R.success("kafka.msg.send.success");
    }

    /** {@return 带标签消息的发送结果} */
    @GetMapping("/sendTs")
    public R<String> sendTag() {
        kafkaTsTemplate.executeInTransaction(new KafkaOperationsCallback(TopicConstant.DEMO_TOPIC_TS, "带有tag的字符消息"));
        return R.success("kafka.msg.send.success");
    }

    /** Kafka消息发送回调。 */
    public static class KafkaOperationsCallback implements KafkaOperations.OperationsCallback<String, String, Boolean> {

        private String topic;
        private Object playload;

        /**
         * 创建Kafka消息发送回调。
         * @param topic 消息主题
         * @param playload 消息载荷
         */
        public KafkaOperationsCallback(String topic, Object playload) {
            this.topic = topic;
            this.playload = playload;
        }

        @Override
        public @NotNull Boolean doInOperations(KafkaOperations kafkaOperations) {
            kafkaOperations.send(topic, playload instanceof String ? playload.toString() : JSON.toJSONString(playload));
            return Boolean.TRUE;
        }

    }

}
