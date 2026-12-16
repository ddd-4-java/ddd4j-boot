package io.ddd4j.boot.mq.mqttmica.bridge.registry;

import org.dromara.mica.mqtt.codec.MqttQoS;
import org.dromara.mica.mqtt.core.annotation.MqttClientSubscribe;
import org.dromara.mica.mqtt.core.deserialize.MqttDeserializer;

import java.lang.reflect.Method;

/**
 * {@link MqttClientSubscribe} 解析后的原生订阅定义。
 *
 * @author <a href="https://github.com/partme-ai">PartMe.AI</a>
 */
public class MicaMqttClientSubscribeDefinition {

    private final Object bean;
    private final String beanName;
    private final Method method;
    private final String[] topicTemplates;
    private final String[] topicFilters;
    private final MqttQoS qos;
    private final String clientTemplateBean;
    private final Class<? extends MqttDeserializer> deserializerType;
    private final boolean classLevelListener;

    private MicaMqttClientSubscribeDefinition(
            Object bean,
            String beanName,
            Method method,
            String[] topicTemplates,
            String[] topicFilters,
            MqttQoS qos,
            String clientTemplateBean,
            Class<? extends MqttDeserializer> deserializerType,
            boolean classLevelListener) {
        this.bean = bean;
        this.beanName = beanName;
        this.method = method;
        this.topicTemplates = topicTemplates;
        this.topicFilters = topicFilters;
        this.qos = qos;
        this.clientTemplateBean = clientTemplateBean;
        this.deserializerType = deserializerType;
        this.classLevelListener = classLevelListener;
    }

    /** {@return 订阅目标实例} */
    public Object getBean() {
        return bean;
    }

    /** {@return 目标在容器中的名称} */
    public String getBeanName() {
        return beanName;
    }

    /** {@return 订阅回调方法} */
    public Method getMethod() {
        return method;
    }

    /** {@return 注解中的主题模板} */
    public String[] getTopicTemplates() {
        return topicTemplates;
    }

    /** {@return 解析后的主题过滤器} */
    public String[] getTopicFilters() {
        return topicFilters;
    }

    /** {@return 订阅服务质量等级} */
    public MqttQoS getQos() {
        return qos;
    }

    /** {@return 客户端模板的Bean名称} */
    public String getClientTemplateBean() {
        return clientTemplateBean;
    }

    /** {@return 消息反序列化器类型} */
    public Class<? extends MqttDeserializer> getDeserializerType() {
        return deserializerType;
    }

    /** {@return 类级监听器标志} */
    public boolean isClassLevelListener() {
        return classLevelListener;
    }

    /**
     * 从方法级注解构建定义。
     *
     * @param bean 订阅目标实例
     * @param beanName 目标在容器中的名称
     * @param method 订阅回调方法
     * @param subscribe 订阅注解
     * @param topicFilters 解析后的主题过滤器
     * @return 方法级回调的订阅定义
     */
    public static MicaMqttClientSubscribeDefinition fromMethod(
            Object bean,
            String beanName,
            Method method,
            MqttClientSubscribe subscribe,
            String[] topicFilters) {
        return new MicaMqttClientSubscribeDefinition(
                bean,
                beanName,
                method,
                subscribe.value(),
                topicFilters,
                subscribe.qos(),
                subscribe.clientTemplateBean(),
                subscribe.deserialize(),
                false);
    }

    /**
     * 从类级注解构建定义（{@code IMqttClientMessageListener} 实现类）。
     *
     * @param bean 订阅目标实例
     * @param beanName 目标在容器中的名称
     * @param subscribe 订阅注解
     * @param topicFilters 解析后的主题过滤器
     * @return 类级消息监听器的订阅定义
     */
    public static MicaMqttClientSubscribeDefinition fromClass(
            Object bean,
            String beanName,
            MqttClientSubscribe subscribe,
            String[] topicFilters) {
        return new MicaMqttClientSubscribeDefinition(
                bean,
                beanName,
                null,
                subscribe.value(),
                topicFilters,
                subscribe.qos(),
                subscribe.clientTemplateBean(),
                subscribe.deserialize(),
                true);
    }
}
