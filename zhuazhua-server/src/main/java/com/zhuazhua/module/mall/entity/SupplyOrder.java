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

/** 宠物用品售卖订单（与公益抢购订单分离）。 */
@Data
@TableName("supply_order")
public class SupplyOrder {
    public static final int WAIT_PAY = 0;
    public static final int PENDING_SHIP = 1;
    public static final int SHIPPED = 2;
    public static final int DONE = 3;
    public static final int CANCELLED = 4;

    @TableId(type = IdType.AUTO)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long orderNo;
    private Long productId;
    private Long shelterId;
    private Long userId;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private Integer status;
    private String receiver;
    @JsonSerialize(using = PhoneMaskSerializer.class)
    private String receiverPhone;
    private String address;
    private String logisticsCompany;
    private String logisticsNo;
    private LocalDateTime shipTime;
    private LocalDateTime createTime;
}
