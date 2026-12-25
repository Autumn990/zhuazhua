package com.zhuazhua.mq;

import cn.hutool.json.JSONUtil;
import com.rabbitmq.client.Channel;
import com.zhuazhua.common.BizException;
import com.zhuazhua.module.mall.service.OrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 异步下单消费者：manual ACK。成功/业务失败 -> ack；系统异常重试 3 次后 nack(requeue=false) 进死信队列。 */
@Slf4j
@Component
public class OrderConsumer {
    private static final int MAX_ATTEMPTS = 3;
    @Resource
    private OrderService orderService;

    @RabbitListener(queues = "${zhuazhua.mq.prefix:}" + MqConstants.ORDER_QUEUE)
    public void onMessage(Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        OrderMessage om;
        try {
            om = JSONUtil.toBean(new String(message.getBody(), StandardCharsets.UTF_8), OrderMessage.class);
        } catch (Exception e) {
            log.error("unparsable order message, send to DLQ", e);
            channel.basicNack(tag, false, false);
            return;
        }
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                orderService.createOrder(om);
                channel.basicAck(tag, false);
                return;
            } catch (BizException be) {
                // 不可重试的业务失败：补偿后确认消息
                log.warn("order business failure orderNo={} reason={}", om.getOrderNo(), be.getMessage());
                orderService.fail(om, be.getMessage());
                channel.basicAck(tag, false);
                return;
            } catch (Exception e) {
                log.error("order consume attempt {}/{} failed orderNo={}", attempt, MAX_ATTEMPTS, om.getOrderNo(), e);
                try {
                    Thread.sleep(200L * attempt);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }
        channel.basicNack(tag, false, false);
    }
}