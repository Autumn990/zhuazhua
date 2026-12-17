package com.zhuazhua.module.mall.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("flash_activity")
public class FlashActivity {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shelterId;
    private Long productId;
    private String title;
    private BigDecimal flashPrice;
    private Integer totalStock;
    private Integer stock;
    private Integer limitPerUser;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer status;
    private Integer warmedUp;
}