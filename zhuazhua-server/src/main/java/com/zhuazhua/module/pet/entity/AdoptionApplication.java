package com.zhuazhua.module.pet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.zhuazhua.common.PhoneMaskSerializer;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("adoption_application")
public class AdoptionApplication {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String appNo;
    private Long petId;
    private Long shelterId;
    private Long userId;
    private String realName;
    @JsonSerialize(using = PhoneMaskSerializer.class)
    private String phone;
    private String city;
    private String occupation;
    private String housing;
    private Integer hasExperience;
    private Integer familyAgree;
    private String reason;
    private Integer status;
    private String rejectReason;
    private Long reviewerId;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
}
