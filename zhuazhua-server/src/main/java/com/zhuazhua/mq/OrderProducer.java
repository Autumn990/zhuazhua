package com.zhuazhua.mq;

import cn.hutool.json.JSONUtil;
import com.zhuazhua.module.mall.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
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
    @Autowired(required = false)
    private ObjectProvider<OrderService> orderServiceProvider;

    public static class OrderCorrelationData extends CorrelationData {
        private final OrderMessage orderMessage;

        public OrderCorrelationData(String id, OrderMessage orderMessage) {
            super(id);
            this.orderMessage = orderMessage;
        }

        public OrderMessage getOrderMessage() {
            return orderMessage;
        }
    }

    @PostConstruct
    public void initCallbacks() {
        rabbitTemplate.setConfirmCallback((correlationData, ack, cause) -> {
            if (!ack) {
                String id = correlationData == null ? "unknown" : correlationData.getId();
                log.error("MQ broker NACK for order message id={} cause={}", id, cause);
                if (correlationData instanceof OrderCorrelationData) {
                    compensate(((OrderCorrelationData) correlationData).getOrderMessage(),
                            "订单提交失败，已自动退回抢购资格，请重试");
                }
            }
        });
        rabbitTemplate.setReturnsCallback(returned -> {
            log.error("MQ message returned (unroutable): exchange={} routingKey={} replyCode={} replyText={} msgId={}",
                    returned.getExchange(), returned.getRoutingKey(),
                    returned.getReplyCode(), returned.getReplyText(),
                    returned.getMessage().getMessageProperties().getMessageId());
            try {
                String body = new String(returned.getMessage().getBody(), StandardCharsets.UTF_8);
                OrderMessage om = JSONUtil.toBean(body, OrderMessage.class);
                compensate(om, "系统路由异常，已自动退回抢购资格，请重试");
            } catch (Exception e) {
                log.error("failed to parse returned MQ message for compensation", e);
            }
        });
    }

    private void compensate(OrderMessage om, String reason) {
        if (om == null || orderServiceProvider == null) {
            return;
        }
        OrderService os = orderServiceProvider.getIfAvailable();
        if (os != null) {
            try {
                os.fail(om, reason);
            } catch (Exception e) {
                log.error("MQ callback compensation failed orderNo={}", om.getOrderNo(), e);
            }
        }
    }

    public void send(OrderMessage om) {
        String msgId = String.valueOf(om.getOrderNo());
        Message msg = MessageBuilder.withBody(JSONUtil.toJsonStr(om).getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setMessageId(msgId)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .build();
        CorrelationData cd = new OrderCorrelationData(msgId, om);
        rabbitTemplate.send(mqPrefix + MqConstants.ORDER_EXCHANGE, MqConstants.ORDER_ROUTING_KEY, msg, cd);
    }
}
