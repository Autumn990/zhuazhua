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
     * 区分“重复消息(orderNo 相同)”与“一人一单重复抢(不同 orderNo)”：后者归还多扣的 Redis 库存但不删已购 Set。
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
            String msg = dup.getMessage() == null ? "" : dup.getMessage();
            if (msg.contains("uk_activity_user")) {
                // 不同 orderNo 触发一人一单唯一键：仅回滚多扣的 Redis 库存，保留已购标记
                flashService.rollbackStockOnly(om.getActivityId());
                flashService.markFailed(om.getOrderNo(), OrderTxService.MSG_ALREADY_ORDERED);
                log.warn("duplicate user order blocked by uk_activity_user, stock restored, orderNo={}", om.getOrderNo());
            } else {
                // 同一消息重复消费：幂等忽略
                flashService.clearMarker(om.getOrderNo());
                log.warn("duplicate order message ignored, orderNo={}", om.getOrderNo());
            }
        } catch (BizException be) {
            if (ErrorCode.CONFLICT.getCode() == be.getCode()
                    && OrderTxService.MSG_ALREADY_ORDERED.equals(be.getMessage())) {
                // 用户已有有效订单：仅回滚多扣库存，保留 users Set 中的合法已购记录
                flashService.rollbackStockOnly(om.getActivityId());
                flashService.markFailed(om.getOrderNo(), be.getMessage());
                log.warn("repeat grab rejected for already-ordered user, stock restored, orderNo={}", om.getOrderNo());
                return;
            }
            throw be;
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
