package com.zhuazhua.security;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Map;

/** 拦截器 1：作用于 /**，恢复 UserHolder 并续期 Token，始终放行。 */
public class RefreshTokenInterceptor implements HandlerInterceptor {
    private final StringRedisTemplate redis;

    public RefreshTokenInterceptor(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) {
        String token = extractToken(req);
        if (token == null || token.isEmpty()) {
            return true;
        }
        String key = SessionKeys.TOKEN_PREFIX + token;
        Map<Object, Object> m = redis.opsForHash().entries(key);
        if (m.isEmpty()) {
            return true;
        }
        Object uidObj = m.get("userId");
        if (uidObj == null) {
            redis.delete(key);
            return true;
        }
        Long userId;
        try {
            userId = Long.valueOf(String.valueOf(uidObj));
        } catch (NumberFormatException e) {
            redis.delete(key);
            return true;
        }
        LoginUser u = new LoginUser();
        u.setUserId(userId);
        u.setRole((String) m.get("role"));
        String sid = (String) m.get("shelterId");
        u.setShelterId(sid == null || sid.isEmpty() ? null : Long.valueOf(sid));
        u.setNickname((String) m.get("nickname"));
        UserHolder.set(u);
        redis.expire(key, SessionKeys.TOKEN_TTL);
        redis.expire(SessionKeys.USER_TOKENS_PREFIX + userId, SessionKeys.TOKEN_TTL.plusMinutes(5));
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        UserHolder.clear();
    }

    public static String extractToken(HttpServletRequest req) {
        String h = req.getHeader(SessionKeys.HEADER);
        if (h != null && h.startsWith("Bearer ")) {
            h = h.substring(7);
        }
        return h;
    }
}
