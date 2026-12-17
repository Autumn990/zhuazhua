package com.zhuazhua.cache;

import cn.hutool.core.util.RandomUtil;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * 缓存治理客户端：
 * 1) 缓存空值(短 TTL) 防穿透；2) SETNX 互斥锁重建防击穿(热点 key)；3) 写库后主动删缓存。
 */
@Slf4j
@Component
public class CacheClient {
    public static final long NULL_TTL_MINUTES = 2;
    private static final long LOCK_TTL_SECONDS = 10;
    private static final int MAX_WAIT_LOOPS = 200;
    private static final long WAIT_MILLIS = 20;

    private static final DefaultRedisScript<Long> UNLOCK = new DefaultRedisScript<>();

    static {
        UNLOCK.setLocation(new ClassPathResource("lua/unlock.lua"));
        UNLOCK.setResultType(Long.class);
    }

    @Resource
    private StringRedisTemplate redis;

    public void set(String key, Object value, long ttl, TimeUnit unit) {
        // TTL 加随机抖动，避免大批 key 同时过期（雪崩）
        long jitter = RandomUtil.randomLong(0, Math.max(1, unit.toSeconds(ttl) / 10 + 1));
        redis.opsForValue().set(key, JSONUtil.toJsonStr(value), unit.toSeconds(ttl) + jitter, TimeUnit.SECONDS);
    }

    /** 事务内：提交后再删缓存（保证先更新数据库、再删缓存）；无事务则立即删除。 */
    public void deleteAfterCommit(String key) {
        if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
            org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(
                    new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            redis.delete(key);
                        }
                    });
        } else {
            redis.delete(key);
        }
    }

    /** 先更新数据库，再调用此方法主动删除缓存。 */
    public void delete(String key) {
        redis.delete(key);
    }

    /**
     * 带互斥锁与空值缓存的查询。
     * 缓存命中 -> 返回；命中空值 -> 返回 null；未命中 -> 抢 SETNX 锁，抢到者查库回写，未抢到者短暂等待后重试。
     */
    public <R, ID> R queryWithMutex(String keyPrefix, ID id, Class<R> type,
                                    Function<ID, R> dbFallback, long ttl, TimeUnit unit) {
        String key = keyPrefix + id;
        String lockKey = "lock:" + key;
        for (int i = 0; i < MAX_WAIT_LOOPS; i++) {
            String json = redis.opsForValue().get(key);
            if (json != null) {
                return json.isEmpty() ? null : JSONUtil.toBean(json, type);
            }
            String token = UUID.randomUUID().toString();
            Boolean locked = redis.opsForValue().setIfAbsent(lockKey, token, LOCK_TTL_SECONDS, TimeUnit.SECONDS);
            if (Boolean.TRUE.equals(locked)) {
                try {
                    // 双重检查：拿到锁前可能已有线程完成重建
                    json = redis.opsForValue().get(key);
                    if (json != null) {
                        return json.isEmpty() ? null : JSONUtil.toBean(json, type);
                    }
                    R r = dbFallback.apply(id);
                    if (r == null) {
                        redis.opsForValue().set(key, "", NULL_TTL_MINUTES, TimeUnit.MINUTES);
                        return null;
                    }
                    set(key, r, ttl, unit);
                    return r;
                } finally {
                    redis.execute(UNLOCK, Collections.singletonList(lockKey), token);
                }
            }
            try {
                Thread.sleep(WAIT_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        log.warn("cache mutex wait timeout, fallback to db, key={}", key);
        return dbFallback.apply(id);
    }
}