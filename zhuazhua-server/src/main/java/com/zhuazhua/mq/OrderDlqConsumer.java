package com.zhuazhua.mq;

import cn.hutool.json.JSONUtil;
import com.rabbitmq.client.Channel;
import com.zhuazhua.module.mall.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 死信消费：多次重试仍失败的订单，回滚 Redis 抢购资格并标记失败。 */
@Slf4j
@Component
public class OrderDlqConsumer {
    @Resource
    private OrderService orderService;

    @RabbitListener(queues = MqConstants.DLQ_QUEUE)
    public void onDead(Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        try {
            OrderMessage om = JSONUtil.toBean(new String(message.getBody(), StandardCharsets.UTF_8), OrderMessage.class);
            log.error("dead-letter order, compensating orderNo={}", om.getOrderNo());
            orderService.fail(om, "系统繁忙，订单创建失败，已退回抢购资格");
        } catch (Exception e) {
            log.error("dead-letter handling failed", e);
        }
        channel.basicAck(tag, false);
    }
}