package com.zhuazhua.module.pet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("application_timeline")
public class ApplicationTimeline {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long applicationId;
    private String node;
    private String remark;
    private LocalDateTime createTime;
}
