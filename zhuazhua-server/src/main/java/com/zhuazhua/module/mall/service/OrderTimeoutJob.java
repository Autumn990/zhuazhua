package com.zhuazhua.module.mall.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.SupplyOrder;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.SupplyOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** 未支付订单超时自动关单定时任务（默认 15 分钟），支持 Redisson 分布式锁防止多实例重复扫表。 */
@Slf4j
@Component
public class OrderTimeoutJob {
    public static final String LOCK_KEY = "lock:order:timeout-cancel";

    @Resource
    private SupplyOrderMapper supplyOrderMapper;
    @Resource
    private MallOrderMapper mallOrderMapper;
    @Resource
    private SupplyService supplyService;
    @Resource
    private MallService mallService;
    @Autowired(required = false)
    private RedissonClient redisson;

    @Value("${zhuazhua.order.pay-timeout-minutes:15}")
    private long payTimeoutMinutes = 15;

    @Scheduled(fixedDelayString = "${zhuazhua.order.timeout-check-ms:60000}")
    public void cancelExpiredUnpaidOrders() {
        RLock lock = null;
        boolean locked = false;
        try {
            if (redisson != null) {
                lock = redisson.getLock(LOCK_KEY);
                locked = lock.tryLock(0, 50, TimeUnit.SECONDS);
                if (!locked) {
                    return;
                }
            }
            LocalDateTime deadline = LocalDateTime.now().minusMinutes(Math.max(1L, payTimeoutMinutes));
            int supplyCancelled = 0;
            List<SupplyOrder> expiredSupplies = supplyOrderMapper.selectList(new LambdaQueryWrapper<SupplyOrder>()
                    .eq(SupplyOrder::getStatus, SupplyOrder.WAIT_PAY)
                    .le(SupplyOrder::getCreateTime, deadline)
                    .orderByAsc(SupplyOrder::getId)
                    .last("LIMIT 100"));
            if (expiredSupplies != null) {
                for (SupplyOrder o : expiredSupplies) {
                    try {
                        if (supplyService.cancelTimeoutOrder(o)) {
                            supplyCancelled++;
                        }
                    } catch (Exception e) {
                        log.error("auto-cancel expired supply order failed, orderNo={}", o.getOrderNo(), e);
                    }
                }
            }

            int mallCancelled = 0;
            List<MallOrder> expiredMalls = mallOrderMapper.selectList(new LambdaQueryWrapper<MallOrder>()
                    .eq(MallOrder::getStatus, MallOrder.WAIT_PAY)
                    .le(MallOrder::getCreateTime, deadline)
                    .orderByAsc(MallOrder::getId)
                    .last("LIMIT 100"));
            if (expiredMalls != null) {
                for (MallOrder o : expiredMalls) {
                    try {
                        if (mallService.cancelTimeoutOrder(o)) {
                            mallCancelled++;
                        }
                    } catch (Exception e) {
                        log.error("auto-cancel expired mall order failed, orderNo={}", o.getOrderNo(), e);
                    }
                }
            }

            if (supplyCancelled > 0 || mallCancelled > 0) {
                log.info("auto-cancelled expired unpaid orders: supply={}, mall={}, timeoutMinutes={}",
                        supplyCancelled, mallCancelled, Math.max(1L, payTimeoutMinutes));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.error("cancelExpiredUnpaidOrders execution failed", e);
        } finally {
            if (locked && lock != null && lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                } catch (Exception e) {
                    log.warn("unlock {} failed", LOCK_KEY, e);
                }
            }
        }
    }
}
