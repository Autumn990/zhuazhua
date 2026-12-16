package com.zhuazhua.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/** 登录会话快照，对应 Redis Hash login:token:{token}。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginUser {
    public static final String ROLE_USER = "USER";
    public static final String ROLE_SHELTER_ADMIN = "SHELTER_ADMIN";

    private Long userId;
    private String role;
    private Long shelterId;
    private String nickname;
}
