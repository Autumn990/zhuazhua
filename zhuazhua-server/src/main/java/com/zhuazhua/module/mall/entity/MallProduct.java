package com.zhuazhua.module.mall.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("mall_product")
public class MallProduct {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shelterId;
    private String name;
    private String category;
    private BigDecimal price;
    private String cover;
    private String imagesJson;
    private String detail;
    /** 可售库存 */
    private Integer stock;
    /** 累计销量 */
    private Integer sales;
    private Integer status;
    private LocalDateTime createTime;
}
