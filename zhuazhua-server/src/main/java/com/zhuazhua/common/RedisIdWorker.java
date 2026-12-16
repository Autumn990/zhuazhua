package com.zhuazhua.common;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** 全局唯一 ID：31 位秒级时间戳 + 32 位当日 Redis 自增序列。 */
@Component
public class RedisIdWorker {
    private static final long BEGIN_SECOND = 1640995200L; // 2022-01-01
    @Resource
    private StringRedisTemplate redis;

    public long nextId(String prefix) {
        LocalDateTime now = LocalDateTime.now();
        long ts = now.toEpochSecond(ZoneOffset.UTC) - BEGIN_SECOND;
        String day = now.format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        Long seq = redis.opsForValue().increment("icr:" + prefix + ":" + day);
        return ts << 32 | seq;
    }
}