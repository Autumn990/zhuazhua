package com.zhuazhua;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.cache.CacheClient;
import com.zhuazhua.common.BizException;
import com.zhuazhua.module.mall.dto.GrabForm;
import com.zhuazhua.module.mall.dto.GrabVO;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.MqConsumeLog;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.MqConsumeLogMapper;
import com.zhuazhua.module.mall.service.FlashService;
import com.zhuazhua.module.mall.service.MallService;
import com.zhuazhua.module.mall.service.OrderService;
import com.zhuazhua.module.pet.entity.AdoptionNotice;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.AdoptionNoticeMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.pet.service.NoticeService;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.mq.OrderMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@org.springframework.test.context.TestPropertySource(properties = {"zhuazhua.sms.mock-code=123456", "zhuazhua.auth.allow-legacy-default-password=true", "zhuazhua.mq.prefix=test.flash."})
class FlashSaleTests {
    @Autowired CacheClient cache;
    @Autowired StringRedisTemplate redis;
    @Autowired PetService petService;
    @Autowired PetMapper petMapper;
    @Autowired NoticeService noticeService;
    @Autowired AdoptionNoticeMapper noticeMapper;
    @Autowired FlashService flashService;
    @Autowired MallService mallService;
    @Autowired OrderService orderService;
    @Autowired FlashActivityMapper activityMapper;
    @Autowired MallOrderMapper orderMapper;
    @Autowired MqConsumeLogMapper logMapper;

    private GrabForm grabForm() {
        GrabForm f = new GrabForm();
        f.setReceiver("测试用户");
        f.setReceiverPhone("13800000000");
        f.setAddress("测试地址 1 号");
        return f;
    }

    // ---------- 工具 ----------
    private <T> List<T> concurrently(int n, java.util.function.IntFunction<T> task) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch go = new CountDownLatch(1);
        List<Future<T>> fs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            final int idx = i;
            fs.add(pool.submit(() -> {
                ready.countDown();
                go.await();
                return task.apply(idx);
            }));
        }
        ready.await();
        go.countDown();
        List<T> out = new ArrayList<>();
        for (Future<T> f : fs) {
            out.add(f.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();
        return out;
    }

    private void await(Supplier<Boolean> cond, int seconds) throws Exception {
        long end = System.currentTimeMillis() + seconds * 1000L;
        while (System.currentTimeMillis() < end) {
            if (cond.get()) {
                return;
            }
            Thread.sleep(100);
        }
        fail("condition not met within " + seconds + "s");
    }

    private FlashActivity newActivity(int stock) {
        FlashActivity a = new FlashActivity();
        a.setShelterId(1L);
        a.setProductId(1L);
        a.setTitle("test-activity");
        a.setFlashPrice(BigDecimal.ZERO);
        a.setTotalStock(stock);
        a.setStock(stock);
        a.setLimitPerUser(1);
        a.setStartTime(LocalDateTime.now().minusHours(1));
        a.setEndTime(LocalDateTime.now().plusHours(1));
        a.setStatus(1);
        a.setWarmedUp(0);
        activityMapper.insert(a);
        return a;
    }

    private void cleanup(FlashActivity a) {
        List<MallOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getActivityId, a.getId()));
        for (MallOrder o : orders) {
            logMapper.delete(new LambdaQueryWrapper<MqConsumeLog>().eq(MqConsumeLog::getMessageId, String.valueOf(o.getOrderNo())));
        }
        orderMapper.delete(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getActivityId, a.getId()));
        activityMapper.deleteById(a.getId());
        redis.delete(Arrays.asList(FlashService.stockKey(a.getId()), FlashService.usersKey(a.getId()), FlashService.infoKey(a.getId())));
    }

    private long orderCount(Long activityId) {
        return orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getActivityId, activityId));
    }

    // ---------- 缓存治理 ----------
    @Test
    void cachePenetration_nullValueCachedAndDbHitOnce() throws Exception {
        redis.delete("test:pen:1");
        AtomicInteger dbCalls = new AtomicInteger();
        concurrently(50, i -> cache.queryWithMutex("test:pen:", 1, Pet.class, id -> {
            dbCalls.incrementAndGet();
            return null;
        }, 1, TimeUnit.MINUTES));
        assertEquals(1, dbCalls.get(), "50 并发查不存在的 key，DB 只应被查询 1 次");
        assertEquals("", redis.opsForValue().get("test:pen:1"), "应缓存空值");
        Long ttl = redis.getExpire("test:pen:1");
        assertTrue(ttl > 0 && ttl <= 120, "空值 TTL 应为短 TTL，实际 " + ttl);
        cache.queryWithMutex("test:pen:", 1, Pet.class, id -> {
            dbCalls.incrementAndGet();
            return null;
        }, 1, TimeUnit.MINUTES);
        assertEquals(1, dbCalls.get(), "空值命中后不再查库");
        redis.delete("test:pen:1");
    }

    @Test
    void cacheBreakdown_hotKeyRebuiltByOneThread() throws Exception {
        redis.delete("test:hot:1");
        AtomicInteger dbCalls = new AtomicInteger();
        List<Pet> res = concurrently(100, i -> cache.queryWithMutex("test:hot:", 1, Pet.class, id -> {
            dbCalls.incrementAndGet();
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {
            }
            Pet p = new Pet();
            p.setId(1L);
            p.setName("hot");
            return p;
        }, 1, TimeUnit.MINUTES));
        assertEquals(1, dbCalls.get(), "热点 key 过期后 100 并发，只应有 1 个线程重建缓存");
        assertTrue(res.stream().allMatch(p -> p != null && "hot".equals(p.getName())));
        redis.delete("test:hot:1");
    }

    @Test
    void petDetail_cachedThenDeletedOnUpdate() {
        redis.delete(PetService.CACHE_PREFIX + 1);
        Pet p1 = petService.getDetail(1L);
        assertEquals("橘子", p1.getName());
        assertNotNull(redis.opsForValue().get(PetService.CACHE_PREFIX + 1), "回写缓存");
        assertEquals("橘子", petService.getDetail(1L).getName());
        Pet patch = new Pet();
        patch.setId(1L);
        patch.setName("橘子2");
        petService.update(patch);
        assertNull(redis.opsForValue().get(PetService.CACHE_PREFIX + 1), "更新后主动删缓存");
        assertEquals("橘子2", petService.getDetail(1L).getName());
        patch.setName("橘子");
        petService.update(patch);
        assertEquals("橘子", petService.getDetail(1L).getName());
        // 下架后详情不可见
        petService.changeStatus(1L, 3);
        assertThrows(BizException.class, () -> petService.getDetail(1L));
        petService.changeStatus(1L, 0);
        assertNotNull(petService.getDetail(1L));
    }

    @Test
    void notice_publishDeletesCache() {
        redis.delete(NoticeService.CACHE_PREFIX + 1);
        AdoptionNotice v1 = noticeService.getPublished(1L);
        assertEquals(1, v1.getVersionNo());
        assertNotNull(redis.opsForValue().get(NoticeService.CACHE_PREFIX + 1));
        AdoptionNotice v2 = noticeService.publish(1L, "新版须知(test)");
        assertNull(redis.opsForValue().get(NoticeService.CACHE_PREFIX + 1));
        assertEquals(v2.getVersionNo(), noticeService.getPublished(1L).getVersionNo());
        // 还原
        noticeMapper.deleteById(v2.getId());
        AdoptionNotice restore = new AdoptionNotice();
        restore.setId(v1.getId());
        restore.setStatus(1);
        noticeMapper.updateById(restore);
        redis.delete(NoticeService.CACHE_PREFIX + 1);
    }

    // ---------- 抢购 ----------
    @Test
    void flash_noOversell_200Users_10Stock() throws Exception {
        FlashActivity a = newActivity(10);
        try {
            flashService.warmup(a.getId());
            List<GrabVO> res = concurrently(200, i -> flashService.grab(a.getId(), 100000L + i, grabForm()));
            long ok = res.stream().filter(r -> "ASYNC_PROCESSING".equals(r.getState())).count();
            long soldOut = res.stream().filter(r -> "SOLD_OUT".equals(r.getState())).count();
            assertEquals(10, ok, "只有 10 人抢到资格");
            assertEquals(190, soldOut);
            assertEquals("0", redis.opsForValue().get(FlashService.stockKey(a.getId())));
            await(() -> orderCount(a.getId()) == 10, 30);
            Thread.sleep(1000);
            assertEquals(10, orderCount(a.getId()), "最终订单数 = 10，无超卖");
            assertEquals(0, activityMapper.selectById(a.getId()).getStock(), "DB 库存扣减为 0 且不为负");
            Set<Long> users = new HashSet<>();
            orderMapper.selectList(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getActivityId, a.getId()))
                    .forEach(o -> users.add(o.getUserId()));
            assertEquals(10, users.size(), "一人一单");
            // 状态轮询
            GrabVO winner = res.stream().filter(r -> "ASYNC_PROCESSING".equals(r.getState())).findFirst().get();
            MallOrder o = orderMapper.selectOne(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getOrderNo, Long.valueOf(winner.getOrderNo())));
            assertEquals("PENDING_SHIP", flashService.status(o.getOrderNo(), o.getUserId()).getStatus());
        } finally {
            cleanup(a);
        }
    }

    @Test
    void flash_oneUserOneOrder_sameUser50Threads() throws Exception {
        FlashActivity a = newActivity(5);
        try {
            flashService.warmup(a.getId());
            List<GrabVO> res = concurrently(50, i -> flashService.grab(a.getId(), 200001L, grabForm()));
            assertEquals(1, res.stream().filter(r -> "ASYNC_PROCESSING".equals(r.getState())).count());
            assertEquals(49, res.stream().filter(r -> "LIMITED".equals(r.getState())).count());
            assertEquals("4", redis.opsForValue().get(FlashService.stockKey(a.getId())));
            await(() -> orderCount(a.getId()) == 1, 20);
            Thread.sleep(500);
            assertEquals(1, orderCount(a.getId()));
        } finally {
            cleanup(a);
        }
    }

    @Test
    void flash_activityIsNotShownAsOngoingWhenRedisWarmupIsMissing() {
        FlashActivity a = newActivity(5);
        try {
            redis.delete(Arrays.asList(FlashService.stockKey(a.getId()), FlashService.usersKey(a.getId()), FlashService.infoKey(a.getId())));
            assertEquals("NOT_WARMED", mallService.activity(a.getId(), true).getPhase());
            flashService.warmup(a.getId());
            assertEquals("ONGOING", mallService.activity(a.getId(), true).getPhase());
        } finally {
            cleanup(a);
        }
    }

    @Test
    void flash_timeWindowStates() {
        FlashActivity a = newActivity(5);
        try {
            assertEquals("NOT_WARMED", flashService.grab(a.getId(), 300001L, grabForm()).getState());
            a.setStartTime(LocalDateTime.now().plusHours(1));
            a.setEndTime(LocalDateTime.now().plusHours(2));
            activityMapper.updateById(a);
            flashService.warmup(a.getId());
            assertEquals("NOT_STARTED", flashService.grab(a.getId(), 300001L, grabForm()).getState());
            redis.opsForHash().put(FlashService.infoKey(a.getId()), "start", "1");
            redis.opsForHash().put(FlashService.infoKey(a.getId()), "end", "2");
            assertEquals("ENDED", flashService.grab(a.getId(), 300001L, grabForm()).getState());
        } finally {
            cleanup(a);
        }
    }

    // ---------- Redisson 锁 + DB 乐观锁 ----------
    @Test
    void db_optimisticLock_noOversellEvenWithoutRedisLua() throws Exception {
        FlashActivity a = newActivity(5);
        try {
            List<Boolean> res = concurrently(50, i -> {
                OrderMessage om = new OrderMessage();
                om.setOrderNo(900000000L + a.getId() * 1000 + i);
                om.setActivityId(a.getId());
                om.setUserId(400000L + i);
                try {
                    orderService.createOrder(om);
                    return true;
                } catch (BizException e) {
                    return false;
                }
            });
            assertEquals(5, res.stream().filter(b -> b).count());
            assertEquals(5, orderCount(a.getId()));
            assertEquals(0, activityMapper.selectById(a.getId()).getStock());
        } finally {
            cleanup(a);
        }
    }

    @Test
    void db_duplicateMessageIsIdempotent() throws Exception {
        FlashActivity a = newActivity(5);
        try {
            OrderMessage om = new OrderMessage();
            om.setOrderNo(800000000L + a.getId());
            om.setActivityId(a.getId());
            om.setUserId(500001L);
            concurrently(10, i -> {
                orderService.createOrder(om);
                return true;
            });
            assertEquals(1, orderCount(a.getId()), "同一消息重复消费只落一单");
            assertEquals(4, activityMapper.selectById(a.getId()).getStock(), "库存只扣一次");
        } finally {
            cleanup(a);
        }
    }

    // ---------- MQ 失败补偿 ----------
    @Test
    void mq_businessFailure_rollsBackQualification() throws Exception {
        FlashActivity a = newActivity(3);
        try {
            flashService.warmup(a.getId());
            FlashActivity zero = new FlashActivity();
            zero.setId(a.getId());
            zero.setStock(0);
            activityMapper.updateById(zero); // DB 库存先被清零，消费端 stock>0 乐观锁将失败
            GrabVO vo = flashService.grab(a.getId(), 600001L, grabForm());
            assertEquals("ASYNC_PROCESSING", vo.getState());
            Long orderNo = Long.valueOf(vo.getOrderNo());
            await(() -> "FAILED".equals(flashService.status(orderNo, 600001L).getStatus()), 20);
            assertEquals("3", redis.opsForValue().get(FlashService.stockKey(a.getId())), "Redis 库存已归还");
            assertFalse(Boolean.TRUE.equals(redis.opsForSet().isMember(FlashService.usersKey(a.getId()), "600001")), "已购记录已回滚");
            assertEquals(0, orderCount(a.getId()));
        } finally {
            cleanup(a);
        }
    }
}