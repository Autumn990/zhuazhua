package com.zhuazhua.module.pet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("adoption_notice")
public class AdoptionNotice {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shelterId;
    private Integer versionNo;
    private String content;
    /** 0草稿 1已发布 2历史 */
    private Integer status;
    private LocalDateTime publishTime;
    private LocalDateTime createTime;
}