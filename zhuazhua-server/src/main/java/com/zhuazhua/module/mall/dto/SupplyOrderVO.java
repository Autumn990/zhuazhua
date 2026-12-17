package com.zhuazhua.module.mall.dto;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.zhuazhua.common.PhoneMaskSerializer;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 宠物用品订单视图。 */
@Data
public class SupplyOrderVO {
    private Long id;
    private String orderNo;
    private Long productId;
    private String productName;
    private String cover;
    private Long shelterId;
    private String shelterName;
    private Long userId;
    private String buyerNickname;
    private Integer quantity;
    private BigDecimal unitPrice;
    private BigDecimal amount;
    private Integer status;
    private String statusName;
    private String receiver;
    @JsonSerialize(using = PhoneMaskSerializer.class)
    private String receiverPhone;
    private String address;
    private String logisticsCompany;
    private String logisticsNo;
    private LocalDateTime shipTime;
    private LocalDateTime createTime;
}
