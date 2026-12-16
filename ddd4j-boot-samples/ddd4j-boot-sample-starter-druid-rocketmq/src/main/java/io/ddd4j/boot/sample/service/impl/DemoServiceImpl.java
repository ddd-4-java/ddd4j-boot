package io.ddd4j.boot.sample.service.impl;

import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import io.ddd4j.boot.sample.entity.DemoEntity;
import io.ddd4j.boot.sample.entity.TxLogEntity;
import io.ddd4j.boot.sample.mapper.DemoMapper;
import io.ddd4j.boot.sample.mapper.TxLogMapper;
import io.ddd4j.boot.sample.service.IDemoService;
import io.ddd4j.boot.sample.setup.TopicConstant;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.LocalTransactionState;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.client.producer.TransactionSendResult;
import org.apache.rocketmq.spring.annotation.ConsumeMode;
import org.apache.rocketmq.spring.annotation.MessageModel;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.UUID;

/**
 * <p>
 * Demo示例表 服务实现类
 * </p>
 *
 * @author ddd4j
 * @since 2023-08-06
 */
@RocketMQMessageListener(
        consumerGroup = "demo",// 消费者分组
        topic = TopicConstant.DEMO_TOPIC,// 要消费的主题
        selectorExpression = "tag1",// 要消费的标签
        consumeMode = ConsumeMode.CONCURRENTLY, // 消费模式:无序和有序
        messageModel = MessageModel.CLUSTERING // 消息模式:广播和集群,默认是集群
)
@Service
@Slf4j
public class DemoServiceImpl extends ServiceImpl<DemoMapper, DemoEntity> implements RocketMQListener<DemoEntity>, IDemoService {

    /**
     * 无参构造，保持 Spring Bean 默认实例化语义。
     */
    public DemoServiceImpl() {
    }

    /**
     * 事务日志 Mapper，用于记录与核对本地事务流水。
     */
    @Autowired
    private TxLogMapper txLogMapper;

    /**
     * RocketMQ 模板客户端，用于发送事务消息与普通消息。
     */
    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    @Override
    public void onMessage(DemoEntity message) {

    }

    @Override
    public boolean save(DemoEntity demo) {
        // 创建事物消息
        String txId = UUID.randomUUID().toString();
        Message<DemoEntity> message = MessageBuilder.withPayload(demo).setHeader("txId", txId).build();
        // 发送半事务消息
        //destination formats: `topicName:tags` message – message Message arg – ext arg
        TransactionSendResult res = rocketMQTemplate.sendMessageInTransaction(TopicConstant.DEMO_TOPIC_TS + ":tag1", message, demo);
        if (res.getLocalTransactionState().equals(LocalTransactionState.COMMIT_MESSAGE) && res.getSendStatus().equals(SendStatus.SEND_OK)) {
            log.info("【生产者】事物消息发送成功；成功结果：{}", res);
            return true;
        } else {
            log.info("【生产者】事务发送失败：失败原因：{}", res);
            return false;
        }
    }

    // 本地事物
    /**
     * 执行示例数据保存操作。
     * @param txId 事务标识
     * @param demo 示例对象
     */
    @Transactional
    public void doSave(String txId, DemoEntity demo) {
        // 本地事物代码
        getBaseMapper().insert(demo);
        //记录日志到数据库,回查使用
        TxLogEntity txLog = new TxLogEntity();
        txLog.setTxLogId(txId);
        txLog.setContent("事物测试");
        txLog.setDate(new Date());
        txLogMapper.insert(txLog);
    }

}