package com.zhuazhua.module.pet.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("pet")
public class Pet {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long shelterId;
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
    private Long ownerUserId;
    private Integer source;
    @TableField(exist = false)
    private String publisherName;
    @TableField(exist = false)
    private String publisherAvatar;
    @TableField(exist = false)
    private String shelterName;
    @TableField(exist = false)
    private String shelterAddress;
    @TableField(exist = false)
    private String shelterCity;
    @TableField(exist = false)
    private Integer shelterCertStatus;
    @TableField(exist = false)
    private Boolean favorited;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
