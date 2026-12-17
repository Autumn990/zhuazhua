package com.zhuazhua.module.mall.service;

import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.mq.OrderMessage;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class OrderService {
    @Resource
    private RedissonClient redisson;
    @Resource
    private OrderTxService txService;
    @Resource
    private FlashService flashService;

    /**
     * 消费端下单：按 活动ID+用户ID 加 Redisson 分布式锁。
     * tryLock 不指定 leaseTime，启用看门狗自动续期(默认 30s，每 10s 续)；
     * Redisson 以 UUID:threadId 标识持有者，unlock 只会释放自己持有的锁，不会误删。
     */
    public void createOrder(OrderMessage om) {
        RLock lock = redisson.getLock("lock:order:" + om.getActivityId() + ":" + om.getUserId());
        boolean locked;
        try {
            locked = lock.tryLock(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while acquiring order lock", e);
        }
        if (!locked) {
            throw new IllegalStateException("获取下单锁超时，稍后重试");
        }
        try {
            txService.create(om);
            flashService.clearMarker(om.getOrderNo());
        } catch (DuplicateKeyException dup) {
            // 重复消费或一人一单唯一键兜底命中：清理可能残留的异常 marker，视为已处理
            flashService.clearMarker(om.getOrderNo());
            log.warn("duplicate order message ignored, orderNo={}", om.getOrderNo());
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /** 失败终态：回滚 Redis 抢购资格并记录失败原因，供前端轮询得到 FAILED。 */
    public void fail(OrderMessage om, String reason) {
        flashService.rollbackQualification(om.getActivityId(), om.getUserId());
        flashService.markFailed(om.getOrderNo(), reason);
    }

    public static BizException notFound() {
        return new BizException(ErrorCode.NOT_FOUND, "订单不存在");
    }
}