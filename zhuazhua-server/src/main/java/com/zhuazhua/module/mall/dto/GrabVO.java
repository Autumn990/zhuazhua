package com.zhuazhua.module.mall.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

/** state: ASYNC_PROCESSING / SOLD_OUT / LIMITED / NOT_STARTED / ENDED / NOT_WARMED */
@Data
@AllArgsConstructor
public class GrabVO {
    private String state;
    private String message;
    private String orderNo;
}