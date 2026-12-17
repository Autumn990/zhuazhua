package com.zhuazhua.module.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.zhuazhua.common.PhoneMaskSerializer;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("`user`")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    @JsonSerialize(using = PhoneMaskSerializer.class)
    private String phone;
    @JsonIgnore
    private String passwordHash;
    private String nickname;
    private String avatar;
    private Integer gender;
    private String city;
    private String bio;
    private String role;
    private Long shelterId;
    private Integer points;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}