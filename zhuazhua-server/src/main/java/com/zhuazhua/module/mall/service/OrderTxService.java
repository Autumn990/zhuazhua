package com.zhuazhua.module.mall.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.MqConsumeLog;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.MqConsumeLogMapper;
import com.zhuazhua.mq.OrderMessage;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;

/** 订单入库事务：幂等日志 + DB 乐观锁扣库存 + 创建订单，三者同事务。锁在外层 OrderService 加，保证锁释放晚于事务提交。 */
@Service
public class OrderTxService {
    @Resource
    private FlashActivityMapper activityMapper;
    @Resource
    private MallOrderMapper orderMapper;
    @Resource
    private MqConsumeLogMapper logMapper;

    @Transactional(rollbackFor = Exception.class)
    public void create(OrderMessage om) {
        // 1. 消费幂等：message_id 唯一键，重复消息直接抛 DuplicateKeyException
        MqConsumeLog log = new MqConsumeLog();
        log.setMessageId(String.valueOf(om.getOrderNo()));
        log.setStatus(1);
        logMapper.insert(log);

        FlashActivity activity = activityMapper.selectById(om.getActivityId());
        if (activity == null) {
            throw new BizException("抢购活动不存在");
        }
        // 2. 业务幂等：同一用户同一活动已有订单则不再处理
        Long exist = orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getActivityId, om.getActivityId()).eq(MallOrder::getUserId, om.getUserId()));
        if (exist > 0) {
            return;
        }
        // 3. DB 乐观锁扣库存：UPDATE ... WHERE id=? AND stock>0
        if (activityMapper.deductStock(om.getActivityId()) == 0) {
            throw new BizException("库存不足");
        }
        // 4. 创建订单(uk_activity_user 为一人一单最终兜底)
        MallOrder order = new MallOrder();
        order.setOrderNo(om.getOrderNo());
        order.setActivityId(activity.getId());
        order.setProductId(activity.getProductId());
        order.setShelterId(activity.getShelterId());
        order.setUserId(om.getUserId());
        order.setAmount(activity.getFlashPrice());
        order.setStatus(MallOrder.PENDING_SHIP);
        order.setReceiver(om.getReceiver());
        order.setReceiverPhone(om.getReceiverPhone());
        order.setAddress(om.getAddress());
        orderMapper.insert(order);
    }
}