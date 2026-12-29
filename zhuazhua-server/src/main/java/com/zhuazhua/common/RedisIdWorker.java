package com.zhuazhua.common;

import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collections;

/** 全局唯一 ID：31 位秒级时间戳 + 32 位当日 Redis 自增序列（Lua 原子 INCR+EXPIRE，3 天自动过期）。 */
@Component
public class RedisIdWorker {
    private static final long BEGIN_SECOND = 1640995200L; // 2022-01-01
    private static final long TTL_SECONDS = Duration.ofDays(3).getSeconds();
    private static final DefaultRedisScript<Long> INCR_EXPIRE = new DefaultRedisScript<>();

    static {
        INCR_EXPIRE.setLocation(new ClassPathResource("lua/incr-expire.lua"));
        INCR_EXPIRE.setResultType(Long.class);
    }

    @Resource
    private StringRedisTemplate redis;

    public long nextId(String prefix) {
        LocalDateTime now = LocalDateTime.now();
        long ts = now.toEpochSecond(ZoneOffset.UTC) - BEGIN_SECOND;
        String day = now.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String key = "icr:" + prefix + ":" + day;
        Long seq = redis.execute(INCR_EXPIRE, Collections.singletonList(key), String.valueOf(TTL_SECONDS));
        if (seq == null) {
            throw new BizException(ErrorCode.SERVER_ERROR, "生成单号失败，请重试");
        }
        return ts << 32 | seq;
    }
}
