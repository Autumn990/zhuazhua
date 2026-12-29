package com.zhuazhua.mq;

import cn.hutool.json.JSONUtil;
import com.rabbitmq.client.Channel;
import com.zhuazhua.module.mall.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 死信消费：仅在补偿成功（或消息不可解析）时 ACK；补偿期间若发生瞬态故障则退避后 requeue 避免风暴。 */
@Slf4j
@Component
public class OrderDlqConsumer {
    @Value("${zhuazhua.mq.dlq-backoff-ms:500}")
    private long dlqBackoffMs = 500L;
    @Resource
    private OrderService orderService;

    @RabbitListener(queues = "${zhuazhua.mq.prefix:}" + MqConstants.DLQ_QUEUE)
    public void onDead(Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        OrderMessage om;
        try {
            om = JSONUtil.toBean(new String(message.getBody(), StandardCharsets.UTF_8), OrderMessage.class);
        } catch (Exception e) {
            log.error("unparsable dead-letter order message, ack and drop for manual inspection", e);
            channel.basicAck(tag, false);
            return;
        }
        try {
            log.error("dead-letter order, compensating orderNo={}", om.getOrderNo());
            orderService.fail(om, "系统繁忙，订单创建失败，已退回抢购资格");
            channel.basicAck(tag, false);
        } catch (Exception e) {
            log.error("dead-letter compensation failed, backing off {}ms and requeue orderNo={}", dlqBackoffMs, om.getOrderNo(), e);
            if (dlqBackoffMs > 0) {
                try {
                    Thread.sleep(dlqBackoffMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                }
            }
            channel.basicNack(tag, false, true);
        }
    }
}
