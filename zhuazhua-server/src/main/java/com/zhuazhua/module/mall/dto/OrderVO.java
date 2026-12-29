package com.zhuazhua.module.mall.dto;

import com.zhuazhua.module.mall.entity.MallOrder;
import lombok.Data;

@Data
public class OrderVO {
    private MallOrder order;
    private String orderNo;
    private String statusName;
    private String statusText;
    private String productName;
    private String cover;
    private String buyerNickname;
}