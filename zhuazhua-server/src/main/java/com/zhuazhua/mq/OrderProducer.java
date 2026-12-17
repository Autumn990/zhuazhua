package com.zhuazhua.mq;

import cn.hutool.json.JSONUtil;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;

@Component
public class OrderProducer {
    @Resource
    private RabbitTemplate rabbitTemplate;

    public void send(OrderMessage om) {
        Message msg = MessageBuilder.withBody(JSONUtil.toJsonStr(om).getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(String.valueOf(om.getOrderNo()))
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        rabbitTemplate.send(MqConstants.ORDER_EXCHANGE, MqConstants.ORDER_ROUTING_KEY, msg);
    }
}