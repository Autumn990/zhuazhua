package com.zhuazhua.module.mall.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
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
import java.math.BigDecimal;

/** 订单入库事务：幂等日志 + DB 乐观锁扣库存 + 创建订单，三者同事务。锁在外层 OrderService 加，保证锁释放晚于事务提交。 */
@Service
public class OrderTxService {
    public static final String MSG_ALREADY_ORDERED = "每人限购 1 份，您已抢购过";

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
        // 2. 业务幂等：同一用户同一活动已有有效订单时明确抛出冲突，由外层仅归还多扣的 Redis 库存
        Long exist = orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getActivityId, om.getActivityId())
                .eq(MallOrder::getUserId, om.getUserId())
                .notIn(MallOrder::getStatus, MallOrder.FAILED, MallOrder.CANCELLED));
        if (exist != null && exist > 0) {
            throw new BizException(ErrorCode.CONFLICT, MSG_ALREADY_ORDERED);
        }
        // 3. DB 乐观锁扣库存：UPDATE ... WHERE id=? AND stock>0
        if (activityMapper.deductStock(om.getActivityId()) == 0) {
            throw new BizException("库存不足");
        }
        // 4. 创建订单：正价活动进入待支付(5)，0 元公益补贴直接进入待发货(1)
        BigDecimal price = activity.getFlashPrice() == null ? BigDecimal.ZERO : activity.getFlashPrice();
        MallOrder order = new MallOrder();
        order.setOrderNo(om.getOrderNo());
        order.setActivityId(activity.getId());
        order.setProductId(activity.getProductId());
        order.setShelterId(activity.getShelterId());
        order.setUserId(om.getUserId());
        order.setAmount(price);
        order.setStatus(price.compareTo(BigDecimal.ZERO) > 0 ? MallOrder.WAIT_PAY : MallOrder.PENDING_SHIP);
        order.setReceiver(om.getReceiver());
        order.setReceiverPhone(om.getReceiverPhone());
        order.setAddress(om.getAddress());
        orderMapper.insert(order);
    }
}
