package com.zhuazhua.module.community.dto;

import lombok.Data;

@Data
public class UserBriefVO {
    private Long id;
    private String nickname;
    private String avatar;
    private String bio;
    private String city;
    private boolean followed;
    // 以下仅主页使用
    private Long followingCount;
    private Long followerCount;
    private Long postCount;
}