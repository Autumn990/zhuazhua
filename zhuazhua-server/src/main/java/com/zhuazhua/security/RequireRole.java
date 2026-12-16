package com.zhuazhua.security;

import java.lang.annotation.*;

/** 声明接口所需角色；未标注时 /admin/** 默认要求 SHELTER_ADMIN，其余已鉴权路径要求任意登录用户。 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireRole {
    String[] value();
}
