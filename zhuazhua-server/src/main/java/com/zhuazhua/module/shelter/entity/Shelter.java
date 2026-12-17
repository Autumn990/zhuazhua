package com.zhuazhua.module.shelter.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("shelter")
public class Shelter {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String logo;
    private String intro;
    private String address;
    private String phone;
    private String businessHours;
    private Integer certStatus;
    private String certImage;
    private LocalDateTime createTime;
}
