package com.zhuazhua.mq;

import org.springframework.amqp.core.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {
    @Value("${zhuazhua.mq.prefix:}")
    private String mqPrefix = "";

    @Bean
    public DirectExchange orderExchange() {
        return new DirectExchange(mqPrefix + MqConstants.ORDER_EXCHANGE, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange(mqPrefix + MqConstants.DLX_EXCHANGE, true, false);
    }

    /** 主队列：持久化，消费失败(nack 且不重回队列)的消息经死信交换机进入死信队列。 */
    @Bean
    public Queue orderQueue() {
        return QueueBuilder.durable(mqPrefix + MqConstants.ORDER_QUEUE)
                .deadLetterExchange(mqPrefix + MqConstants.DLX_EXCHANGE)
                .deadLetterRoutingKey(MqConstants.DLQ_ROUTING_KEY)
                .build();
    }

    @Bean
    public Queue deadLetterQueue() {
        return QueueBuilder.durable(mqPrefix + MqConstants.DLQ_QUEUE).build();
    }

    @Bean
    public Binding orderBinding() {
        return BindingBuilder.bind(orderQueue()).to(orderExchange()).with(MqConstants.ORDER_ROUTING_KEY);
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder.bind(deadLetterQueue()).to(deadLetterExchange()).with(MqConstants.DLQ_ROUTING_KEY);
    }
}