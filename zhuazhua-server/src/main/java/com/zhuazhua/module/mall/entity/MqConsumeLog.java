package com.zhuazhua.module.mall.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("mq_consume_log")
public class MqConsumeLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String messageId;
    private Integer status;
}