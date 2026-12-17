package com.zhuazhua.module.pet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户送养申请：审核通过后才生成正式宠物档案（pet）。 */
@Data
@TableName("pet_submission")
public class PetSubmission {
    public static final int STATUS_PENDING = 0;
    public static final int STATUS_APPROVED = 1;
    public static final int STATUS_REJECTED = 2;
    public static final int STATUS_WITHDRAWN = 3;

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String city;
    private String name;
    private String species;
    private String breed;
    private Integer gender;
    private Integer ageMonth;
    private String size;
    private Integer vaccinated;
    private Integer neutered;
    private Integer dewormed;
    private String health;
    private String personality;
    private String story;
    private String cover;
    private String imagesJson;
    private Integer status;
    private String rejectReason;
    private Long reviewerId;
    private LocalDateTime reviewTime;
    private Long shelterId;
    private Long petId;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
