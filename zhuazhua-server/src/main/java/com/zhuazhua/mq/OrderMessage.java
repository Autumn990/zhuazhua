package com.zhuazhua.mq;

import lombok.Data;

@Data
public class OrderMessage {
    private Long orderNo;
    private Long activityId;
    private Long userId;
    private String receiver;
    private String receiverPhone;
    private String address;
}