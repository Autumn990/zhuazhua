package com.zhuazhua.security;

import java.lang.annotation.*;

/** 标注无需登录即可访问的接口（公开浏览类）。 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Anonymous {
}
