package com.zhuazhua.module.shelter.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDate;

@Data
@TableName("daily_stat")
public class DailyStat {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shelterId;
    private LocalDate statDate;
    private Integer newPets;
    private Integer newApplications;
    private Integer adopted;
    private Integer newOrders;
    private Integer pageViews;
}
