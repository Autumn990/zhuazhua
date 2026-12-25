package com.zhuazhua.module.shelter.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("audit_log")
public class AuditLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String traceId;
    private Long operatorId;
    private String role;
    private Long shelterId;
    private String action;
    private String target;
    private String detail;
    private LocalDateTime createTime;
}
