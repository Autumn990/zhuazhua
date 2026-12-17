package com.zhuazhua.module.mall.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/** status: CREATING / PENDING_SHIP / SHIPPED / DONE / FAILED */
@Data
@AllArgsConstructor
public class OrderStatusVO {
    private String orderNo;
    private String status;
    private String failReason;
    private String logisticsCompany;
    private String logisticsNo;
}