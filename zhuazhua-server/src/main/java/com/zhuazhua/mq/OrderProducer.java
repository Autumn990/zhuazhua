package com.zhuazhua.mq;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;

@Slf4j
@Component
public class OrderProducer {
    @Value("${zhuazhua.mq.prefix:}")
    private String mqPrefix = "";
    @Resource
    private RabbitTemplate rabbitTemplate;

    @PostConstruct
    public void initCallbacks() {
        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                String id = correlationData == null ? "unknown" : correlationData.getId();
                log.error("MQ broker NACK for order message id={} cause={}", id, cause);
            }
        });
        rabbitTemplate.setReturnsCallback(returned ->
                log.error("MQ message returned (unroutable): exchange={} routingKey={} replyCode={} replyText={} msgId={}",
                        returned.getExchange(), returned.getRoutingKey(),
                        returned.getReplyCode(), returned.getReplyText(),
                        returned.getMessage().getMessageProperties().getMessageId()));
    }

    public void send(OrderMessage om) {
        String msgId = String.valueOf(om.getOrderNo());
        Message msg = MessageBuilder.withBody(JSONUtil.toJsonStr(om).getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(msgId)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        CorrelationData cd = new CorrelationData(msgId);
        rabbitTemplate.send(mqPrefix + MqConstants.ORDER_EXCHANGE, MqConstants.ORDER_ROUTING_KEY, msg, cd);
    }
}
