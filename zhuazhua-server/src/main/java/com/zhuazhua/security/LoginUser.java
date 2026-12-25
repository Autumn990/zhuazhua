package com.zhuazhua.security;

import lombok.Data;

import java.io.Serializable;

@Data
public class LoginUser implements Serializable {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_SHELTER_ADMIN = "SHELTER_ADMIN";
    public static final String ROLE_PLATFORM_ADMIN = "PLATFORM_ADMIN";

    private Long userId;
    private String role;
    private Long shelterId;
    private String nickname;
}
