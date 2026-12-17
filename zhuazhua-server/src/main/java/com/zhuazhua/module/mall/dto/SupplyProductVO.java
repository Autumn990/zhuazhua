package com.zhuazhua.module.mall.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 宠物用品售卖商品视图（含库存、销量与所属救助站信息）。 */
@Data
public class SupplyProductVO {
    private Long id;
    private Long shelterId;
    private String shelterName;
    private String city;
    private String name;
    private String category;
    private BigDecimal price;
    private String cover;
    private List<String> images;
    private String detail;
    private Integer stock;
    private Integer sales;
}
