package com.zhuazhua.security;

public final class UserHolder {
    private static final ThreadLocal<LoginUser> USER = new ThreadLocal<>();
    /** 仅在 /admin/** 请求内有值，MyBatis-Plus 租户拦截器据此追加 shelter_id 条件。 */
    private static final ThreadLocal<Long> SHELTER_SCOPE = new ThreadLocal<>();

    private UserHolder() {
    }

    public static void set(LoginUser u) {
        USER.set(u);
    }

    public static LoginUser get() {
        return USER.get();
    }

    public static Long userId() {
        LoginUser u = USER.get();
        return u == null ? null : u.getUserId();
    }

    public static void setShelterScope(Long shelterId) {
        SHELTER_SCOPE.set(shelterId);
    }

    public static Long shelterScope() {
        return SHELTER_SCOPE.get();
    }

    /** 管理端业务代码获取当前救助站 ID，缺失即视为越权。 */
    public static Long requireShelterId() {
        Long id = SHELTER_SCOPE.get();
        if (id == null) {
            throw new com.zhuazhua.common.BizException(com.zhuazhua.common.ErrorCode.FORBIDDEN);
        }
        return id;
    }

    public static void clear() {
        USER.remove();
        SHELTER_SCOPE.remove();
    }
}
