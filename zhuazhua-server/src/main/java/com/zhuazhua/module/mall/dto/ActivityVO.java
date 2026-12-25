package com.zhuazhua.module.mall.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ActivityVO {
    private Long id;
    private Long shelterId;
    /** 所属救助站所在城市（如「武汉」，与前端城市选择器一致） */
    private String city;
    /** 所属救助站名称 */
    private String shelterName;
    private String title;
    private Long productId;
    private String productName;
    /** 关联商品分类（用于商城动态分类筛选） */
    private String category;
    private String cover;
    private BigDecimal originalPrice;
    private BigDecimal flashPrice;
    private Integer totalStock;
    private Integer remainStock;
    private Integer limitPerUser;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    /** 后台字段：0未发布 1已发布 2已关闭 */
    private Integer status;
    private Integer warmedUp;
    /** DRAFT(未发布) / NOT_STARTED / ONGOING / NOT_WARMED / SOLD_OUT / ENDED / CLOSED */
    private String phase;
}
