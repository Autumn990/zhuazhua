package com.zhuazhua.security;

import java.time.Duration;

public final class SessionKeys {
    public static final String TOKEN_PREFIX = "login:token:";
    public static final String USER_TOKENS_PREFIX = "login:user:tokens:";
    public static final String LOGIN_FAIL_PREFIX = "login:fail:";
    public static final String CODE_PREFIX = "login:code:";
    public static final Duration TOKEN_TTL = Duration.ofMinutes(30);
    public static final Duration CODE_TTL = Duration.ofMinutes(5);
    public static final String HEADER = "Authorization";

    private SessionKeys() {
    }
}
