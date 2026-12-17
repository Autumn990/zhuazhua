package com.zhuazhua.mq;

public final class MqConstants {
    public static final String ORDER_EXCHANGE = "zhuazhua.order.exchange";
    public static final String ORDER_QUEUE = "zhuazhua.order.queue";
    public static final String ORDER_ROUTING_KEY = "order.create";
    public static final String DLX_EXCHANGE = "zhuazhua.order.dlx";
    public static final String DLQ_QUEUE = "zhuazhua.order.dlq";
    public static final String DLQ_ROUTING_KEY = "order.dead";

    private MqConstants() {
    }
}