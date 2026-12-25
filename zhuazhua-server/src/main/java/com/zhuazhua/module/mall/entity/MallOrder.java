package com.zhuazhua.module.mall.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.zhuazhua.common.PhoneMaskSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mall_order")
public class MallOrder {
    public static final int CREATING = 0;
    public static final int PENDING_SHIP = 1;
    public static final int SHIPPED = 2;
    public static final int DONE = 3;
    public static final int FAILED = 4;
    /** 新增状态（不改动 0~4 历史编号）：5待支付 6已取消 */
    public static final int WAIT_PAY = 5;
    public static final int CANCELLED = 6;

    @TableId(type = IdType.AUTO)
    private Long id;
    /** 雪花订单号超出 JS 安全整数，序列化为字符串避免前端精度丢失。 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderNo;
    private Long activityId;
    private Long productId;
    private Long shelterId;
    private Long userId;
    private BigDecimal amount;
    private Integer status;
    private String failReason;
    private String receiver;
    @JsonSerialize(using = PhoneMaskSerializer.class)
    private String receiverPhone;
    private String address;
    private String logisticsCompany;
    private String logisticsNo;
    private LocalDateTime shipTime;
    private LocalDateTime createTime;
}
