package com.zhuazhua.module.mall.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.RedisIdWorker;
import com.zhuazhua.module.mall.dto.GrabForm;
import com.zhuazhua.module.mall.dto.GrabVO;
import com.zhuazhua.module.mall.dto.OrderStatusVO;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.mq.OrderMessage;
import com.zhuazhua.mq.OrderProducer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

@Slf4j
@Service
public class FlashService {
    private static final DefaultRedisScript<Long> SECKILL = script("lua/seckill.lua");
    private static final DefaultRedisScript<Long> ROLLBACK = script("lua/seckill-rollback.lua");
    private static final Duration MARKER_TTL = Duration.ofHours(1);

    private static DefaultRedisScript<Long> script(String path) {
        DefaultRedisScript<Long> s = new DefaultRedisScript<>();
        s.setLocation(new ClassPathResource(path));
        s.setResultType(Long.class);
        return s;
    }

    @Resource
    private StringRedisTemplate redis;
    @Resource
    private FlashActivityMapper activityMapper;
    @Resource
    private MallOrderMapper orderMapper;
    @Resource
    private RedisIdWorker idWorker;
    @Resource
    private OrderProducer producer;

    public static String stockKey(Long id) {
        return "flash:stock:" + id;
    }

    public static String usersKey(Long id) {
        return "flash:users:" + id;
    }

    public static String infoKey(Long id) {
        return "flash:info:" + id;
    }

    public static String markerKey(Long orderNo) {
        return "flash:order:" + orderNo;
    }

    /** 后台：将活动库存、起止时间、状态预热到 Redis，并从 DB 回灌历史已购用户集合防止重预热绕过限购。 */
    public void warmup(Long activityId) {
        FlashActivity a = activityMapper.selectById(activityId);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        if (a.getStatus() != null && a.getStatus() == 2) {
            throw new BizException(ErrorCode.CONFLICT, "活动已关闭，不可预热");
        }
        long start = toMillis(a.getStartTime());
        long end = toMillis(a.getEndTime());
        if (Boolean.TRUE.equals(redis.hasKey(infoKey(activityId))) && System.currentTimeMillis() >= start) {
            throw new BizException(ErrorCode.CONFLICT, "活动已开始，不可重复预热");
        }
        Duration ttl = Duration.ofMillis(Math.max(end - System.currentTimeMillis(), 0)).plusDays(1);
        redis.opsForValue().set(stockKey(activityId), String.valueOf(a.getStock()), ttl);
        // 回灌历史有效订单的已购用户集合，防止重预热后旧用户再次抢购造成 Redis 库存泄漏
        redis.delete(usersKey(activityId));
        List<MallOrder> boughtOrders = orderMapper.selectList(new LambdaQueryWrapper<MallOrder>()
                .select(MallOrder::getUserId)
                .eq(MallOrder::getActivityId, activityId)
                .notIn(MallOrder::getStatus, MallOrder.FAILED, MallOrder.CANCELLED));
        if (boughtOrders != null && !boughtOrders.isEmpty()) {
            String[] userIds = boughtOrders.stream()
                    .map(MallOrder::getUserId)
                    .filter(Objects::nonNull)
                    .map(String::valueOf)
                    .distinct()
                    .toArray(String[]::new);
            if (userIds.length > 0) {
                redis.opsForSet().add(usersKey(activityId), userIds);
                redis.expire(usersKey(activityId), ttl);
            }
        }
        Map<String, String> info = new HashMap<>();
        info.put("start", String.valueOf(start));
        info.put("end", String.valueOf(end));
        info.put("status", "1");
        redis.opsForHash().putAll(infoKey(activityId), info);
        redis.expire(infoKey(activityId), ttl);
        FlashActivity upd = new FlashActivity();
        upd.setId(activityId);
        upd.setWarmedUp(1);
        // 预热即上架：未发布的草稿活动在预热时自动发布
        if (a.getStatus() == null || a.getStatus() == 0) {
            upd.setStatus(1);
        }
        activityMapper.updateById(upd);
    }

    /** C 端抢购：直接执行 Lua 原子校验（正常路径 0 次 MySQL 查询）-> 生成订单号 -> 投递 MQ -> 立即返回。 */
    public GrabVO grab(Long activityId, Long userId, GrabForm form) {
        if (form == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写收货信息");
        }
        Long r = redis.execute(SECKILL,
                Arrays.asList(stockKey(activityId), usersKey(activityId), infoKey(activityId)),
                String.valueOf(userId), String.valueOf(System.currentTimeMillis()));
        int code = r == null ? -1 : r.intValue();
        switch (code) {
            case 0:
                break;
            case 1:
                return new GrabVO("SOLD_OUT", "来晚啦，物资已被抢光", null);
            case 2:
                return new GrabVO("LIMITED", "每人限购 1 份，您已抢购过", null);
            case 3:
                return new GrabVO("NOT_STARTED", "活动尚未开始", null);
            case 4:
                return new GrabVO("ENDED", "活动已结束", null);
            case 5: {
                // 仅在未预热时回源 DB 区分“不存在/已关闭/未预热”，不给正常秒杀路径增加 DB 压力
                FlashActivity a = activityMapper.selectById(activityId);
                if (a == null) {
                    throw new BizException(ErrorCode.NOT_FOUND, "活动不存在");
                }
                if (a.getStatus() != null && a.getStatus() == 2) {
                    throw new BizException(ErrorCode.CONFLICT, "活动已关闭");
                }
                return new GrabVO("NOT_WARMED", "活动尚未开放", null);
            }
            case 6:
                throw new BizException(ErrorCode.CONFLICT, "活动已关闭");
            default:
                throw new BizException(ErrorCode.SERVER_ERROR);
        }
        long orderNo = idWorker.nextId("order");
        Map<String, String> marker = new HashMap<>();
        marker.put("userId", String.valueOf(userId));
        marker.put("state", "CREATING");
        redis.opsForHash().putAll(markerKey(orderNo), marker);
        redis.expire(markerKey(orderNo), MARKER_TTL);

        OrderMessage om = new OrderMessage();
        om.setOrderNo(orderNo);
        om.setActivityId(activityId);
        om.setUserId(userId);
        om.setReceiver(form.getReceiver());
        om.setReceiverPhone(form.getReceiverPhone());
        om.setAddress(form.getAddress());
        try {
            producer.send(om);
        } catch (Exception e) {
            log.error("send order message failed, rollback qualification", e);
            rollbackQualification(activityId, userId);
            redis.delete(markerKey(orderNo));
            throw new BizException(ErrorCode.SERVER_ERROR, "系统繁忙，请重试");
        }
        return new GrabVO("ASYNC_PROCESSING", "抢购资格已锁定，订单异步创建中", String.valueOf(orderNo));
    }

    /** 订单状态轮询：优先查库；库中尚无记录时看 Redis 标记（创建中/失败）。 */
    public OrderStatusVO status(Long orderNo, Long userId) {
        MallOrder o = orderMapper.selectOne(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getOrderNo, orderNo));
        if (o != null) {
            if (!o.getUserId().equals(userId)) {
                throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
            }
            return new OrderStatusVO(String.valueOf(orderNo), statusName(o.getStatus()), o.getFailReason(),
                    o.getLogisticsCompany(), o.getLogisticsNo());
        }
        Map<Object, Object> m = redis.opsForHash().entries(markerKey(orderNo));
        if (m.isEmpty() || !String.valueOf(userId).equals(m.get("userId"))) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return new OrderStatusVO(String.valueOf(orderNo), String.valueOf(m.get("state")),
                (String) m.get("reason"), null, null);
    }

    /** 回滚资格：从已购集合移除用户并归还库存（用于创建失败补偿/取消订单）。 */
    public void rollbackQualification(Long activityId, Long userId) {
        redis.execute(ROLLBACK, List.of(stockKey(activityId), usersKey(activityId)), String.valueOf(userId));
    }

    /** 仅归还 Redis 多扣的库存，保留已购用户集合（用于重复限购拦截，避免误删合法已购记录）。 */
    public void rollbackStockOnly(Long activityId) {
        String key = stockKey(activityId);
        if (Boolean.TRUE.equals(redis.hasKey(key))) {
            redis.opsForValue().increment(key);
        }
    }

    public void markFailed(Long orderNo, String reason) {
        Map<String, String> m = new HashMap<>();
        m.put("state", "FAILED");
        m.put("reason", reason == null ? "" : reason);
        redis.opsForHash().putAll(markerKey(orderNo), m);
        redis.expire(markerKey(orderNo), MARKER_TTL);
    }

    public void clearMarker(Long orderNo) {
        redis.delete(markerKey(orderNo));
    }

    public static String statusName(Integer s) {
        if (s == null) {
            return "FAILED";
        }
        switch (s) {
            case MallOrder.CREATING:
                return "CREATING";
            case MallOrder.PENDING_SHIP:
                return "PENDING_SHIP";
            case MallOrder.SHIPPED:
                return "SHIPPED";
            case MallOrder.DONE:
                return "DONE";
            case MallOrder.WAIT_PAY:
                return "WAIT_PAY";
            case MallOrder.CANCELLED:
                return "CANCELLED";
            default:
                return "FAILED";
        }
    }

    private static long toMillis(LocalDateTime t) {
        return t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
}
