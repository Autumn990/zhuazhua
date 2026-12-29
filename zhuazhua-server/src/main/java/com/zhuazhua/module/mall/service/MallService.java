package com.zhuazhua.module.mall.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.CityUtils;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.mall.dto.ActivityForm;
import com.zhuazhua.module.mall.dto.ActivityVO;
import com.zhuazhua.module.mall.dto.OrderVO;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.MallProductMapper;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 公益商品 / 抢购活动 / 订单的查询与后台管理。后台调用时 shelter_id 由租户拦截器自动隔离。 */
@Service
public class MallService {
    @Resource
    private MallProductMapper productMapper;
    @Resource
    private FlashActivityMapper activityMapper;
    @Resource
    private MallOrderMapper orderMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private ShelterMapper shelterMapper;
    @Resource
    private StringRedisTemplate redis;
    @Resource
    private MessageService messageService;
    @Autowired(required = false)
    private FlashService flashService;
    @Autowired(required = false)
    private AuditLogService auditLogService;
    @Value("${zhuazhua.pay.allow-mock-pay:false}")
    private boolean allowMockPay;

    // ---------- 商品 ----------
    public PageResult<MallProduct> products(String category, String keyword, Integer status, int page, int size) {
        return PageResult.of(productMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<MallProduct>()
                .eq(status != null, MallProduct::getStatus, status)
                .eq(StringUtils.hasText(category), MallProduct::getCategory, category)
                .like(StringUtils.hasText(keyword), MallProduct::getName, keyword)
                .orderByDesc(MallProduct::getId)));
    }

    /** 后台全量商品状态汇总（用于准确展示在售/已下架 KPI，不受分页片段影响）。 */
    public Map<String, Long> productSummary() {
        long total = productMapper.selectCount(null);
        long onShelf = productMapper.selectCount(new LambdaQueryWrapper<MallProduct>().eq(MallProduct::getStatus, 1));
        Map<String, Long> out = new LinkedHashMap<>();
        out.put("total", total);
        out.put("onShelf", onShelf);
        out.put("offShelf", Math.max(0L, total - onShelf));
        return out;
    }

    public MallProduct product(Long id) {
        MallProduct p = productMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在或已下架");
        }
        return p;
    }

    private static String requireCategory(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请选择商品分类");
        }
        String c = raw.trim();
        if (c.length() > 16) {
            throw new BizException(ErrorCode.BAD_REQUEST, "商品分类最多 16 个字");
        }
        return c;
    }

    private static String requireName(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "商品名称不能为空");
        }
        String n = raw.trim();
        if (n.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "商品名称最多 64 个字");
        }
        return n;
    }

    public MallProduct createProduct(MallProduct p, Long shelterId) {
        p.setName(requireName(p.getName()));
        p.setCategory(requireCategory(p.getCategory()));
        if (p.getCover() != null && p.getCover().length() > 255) {
            throw new BizException(ErrorCode.BAD_REQUEST, "封面图地址过长（最多 255 字符）");
        }
        if (p.getImagesJson() != null && p.getImagesJson().length() > 2000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片列表过长");
        }
        if (p.getPrice() != null && p.getPrice().signum() < 0) {
            throw new BizException("商品价格不能为负数");
        }
        if (p.getStock() != null && p.getStock() < 0) {
            throw new BizException("商品库存不能为负数");
        }
        if (p.getStock() == null) {
            p.setStock(100);
        }
        p.setSales(0);
        p.setId(null);
        p.setShelterId(shelterId);
        if (p.getStatus() == null) {
            p.setStatus(1);
        }
        productMapper.insert(p);
        return p;
    }

    public void updateProduct(MallProduct p) {
        if (p.getName() != null) {
            p.setName(requireName(p.getName()));
        }
        if (p.getCategory() != null) {
            p.setCategory(requireCategory(p.getCategory()));
        }
        if (p.getCover() != null && p.getCover().length() > 255) {
            throw new BizException(ErrorCode.BAD_REQUEST, "封面图地址过长（最多 255 字符）");
        }
        if (p.getImagesJson() != null && p.getImagesJson().length() > 2000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片列表过长");
        }
        if (p.getPrice() != null && p.getPrice().signum() < 0) {
            throw new BizException("商品价格不能为负数");
        }
        if (p.getStock() != null && p.getStock() < 0) {
            throw new BizException("商品库存不能为负数");
        }
        // 禁止通过编辑接口篡改累计销量与归属救助站
        p.setSales(null);
        p.setShelterId(null);
        if (productMapper.updateById(p) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
    }

    // ---------- 活动 ----------
    public List<ActivityVO> activities(boolean onlyPublished) {
        return activities(onlyPublished, null);
    }

    public List<ActivityVO> activities(boolean onlyPublished, String city) {
        LambdaQueryWrapper<FlashActivity> qw = new LambdaQueryWrapper<FlashActivity>()
                .eq(onlyPublished, FlashActivity::getStatus, 1)
                .orderByDesc(FlashActivity::getStartTime)
                .last("LIMIT 100");
        if (StringUtils.hasText(city)) {
            String c = normalizeCity(city);
            List<Long> shelterIds = shelterMapper.selectList(null).stream()
                    .filter(sh -> c.equals(cityOfAddress(sh.getAddress())))
                    .map(Shelter::getId)
                    .collect(Collectors.toList());
            if (shelterIds.isEmpty()) {
                return new ArrayList<>();
            }
            qw.in(FlashActivity::getShelterId, shelterIds);
        }
        List<FlashActivity> list = activityMapper.selectList(qw);
        List<ActivityVO> vos = toVOs(list);
        if (!StringUtils.hasText(city)) {
            return vos;
        }
        return vos.stream()
                .sorted(Comparator.comparingInt((ActivityVO v) -> phaseRank(v.getPhase()))
                        .thenComparing(v -> v.getStartTime() == null ? LocalDateTime.MIN : v.getStartTime(), Comparator.reverseOrder()))
                .collect(Collectors.toList());
    }

    private static int phaseRank(String phase) {
        if ("ONGOING".equals(phase)) return 0;
        if ("NOT_STARTED".equals(phase)) return 1;
        if ("SOLD_OUT".equals(phase)) return 2;
        if ("ENDED".equals(phase)) return 3;
        return 4;
    }

    static String normalizeCity(String city) {
        return CityUtils.normalize(city);
    }

    static String cityOfAddress(String address) {
        return CityUtils.cityOfAddress(address);
    }

    public ActivityVO activity(Long id, boolean onlyPublished) {
        FlashActivity a = activityMapper.selectById(id);
        if (a == null || onlyPublished && a.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        return toVOs(List.of(a)).get(0);
    }

    public Long createActivity(ActivityForm f, Long shelterId) {
        check(f);
        MallProduct p = productMapper.selectById(f.getProductId());
        if (p == null) {
            throw new BizException("商品不存在或不属于本救助站");
        }
        FlashActivity a = new FlashActivity();
        fill(a, f);
        a.setShelterId(shelterId);
        a.setStock(f.getTotalStock());
        a.setLimitPerUser(1);
        a.setStatus(0);
        a.setWarmedUp(0);
        activityMapper.insert(a);
        return a.getId();
    }

    public void updateActivity(Long id, ActivityForm f) {
        check(f);
        FlashActivity old = activityMapper.selectById(id);
        if (old == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        if (old.getWarmedUp() != null && old.getWarmedUp() == 1) {
            throw new BizException(ErrorCode.CONFLICT, "活动已预热，不可修改");
        }
        if (productMapper.selectById(f.getProductId()) == null) {
            throw new BizException("商品不存在或不属于本救助站");
        }
        FlashActivity a = new FlashActivity();
        fill(a, f);
        a.setId(id);
        a.setStock(f.getTotalStock());
        activityMapper.updateById(a);
    }

    /** 发布(1) / 关闭(2)。关闭时清除 Redis 活动信息，后续抢购立即被拒绝。 */
    public void changeActivityStatus(Long id, int status) {
        if (status != 1 && status != 2) {
            throw new BizException(ErrorCode.BAD_REQUEST, "活动状态仅支持发布(1)或关闭(2)");
        }
        FlashActivity old = activityMapper.selectById(id);
        if (old == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        FlashActivity a = new FlashActivity();
        a.setId(id);
        a.setStatus(status);
        if (status == 2) {
            a.setWarmedUp(0);
        }
        activityMapper.updateById(a);
        if (status == 2) {
            redis.delete(List.of(FlashService.stockKey(id), FlashService.infoKey(id), FlashService.usersKey(id)));
        }
    }

    private void check(ActivityForm f) {
        if (!f.getEndTime().isAfter(f.getStartTime())) {
            throw new BizException("结束时间必须晚于开始时间");
        }
        if (f.getFlashPrice() != null && f.getFlashPrice().signum() < 0) {
            throw new BizException("抢购价不能为负数");
        }
    }

    private void fill(FlashActivity a, ActivityForm f) {
        a.setTitle(f.getTitle().trim());
        a.setProductId(f.getProductId());
        a.setFlashPrice(f.getFlashPrice() == null ? java.math.BigDecimal.ZERO : f.getFlashPrice());
        a.setTotalStock(f.getTotalStock());
        a.setStartTime(f.getStartTime());
        a.setEndTime(f.getEndTime());
    }

    private List<ActivityVO> toVOs(List<FlashActivity> list) {
        if (list.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, MallProduct> prods = productMapper.selectBatchIds(
                        list.stream().map(FlashActivity::getProductId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(MallProduct::getId, x -> x));
        Set<Long> shelterIds = list.stream().map(FlashActivity::getShelterId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Shelter> shelters = shelterIds.isEmpty() ? Collections.emptyMap()
                : shelterMapper.selectBatchIds(shelterIds).stream().collect(Collectors.toMap(Shelter::getId, x -> x));
        // 批量 multiGet 读取 Redis 剩余库存 + pipeline 批量检查 infoKey，避免循环内 N 次网络往返
        List<String> stockKeys = list.stream().map(a -> FlashService.stockKey(a.getId())).collect(Collectors.toList());
        List<String> stockVals = redis == null ? Collections.emptyList() : redis.opsForValue().multiGet(stockKeys);
        List<Object> infoExists = redis == null ? Collections.emptyList()
                : redis.executePipelined((RedisCallback<Object>) conn -> {
                    for (FlashActivity a : list) {
                        conn.exists(FlashService.infoKey(a.getId()).getBytes(StandardCharsets.UTF_8));
                    }
                    return null;
                });
        LocalDateTime now = LocalDateTime.now();
        List<ActivityVO> out = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            FlashActivity a = list.get(i);
            ActivityVO v = new ActivityVO();
            v.setId(a.getId());
            v.setShelterId(a.getShelterId());
            Shelter sh = shelters.get(a.getShelterId());
            if (sh != null) {
                v.setShelterName(sh.getName());
                v.setCity(cityOfAddress(sh.getAddress()));
            }
            v.setTitle(a.getTitle());
            v.setProductId(a.getProductId());
            MallProduct p = prods.get(a.getProductId());
            if (p != null) {
                v.setProductName(p.getName());
                v.setCategory(p.getCategory());
                v.setCover(p.getCover());
                v.setOriginalPrice(p.getPrice());
            }
            v.setFlashPrice(a.getFlashPrice());
            v.setTotalStock(a.getTotalStock());
            String s = (stockVals != null && i < stockVals.size()) ? stockVals.get(i) : null;
            int remain = s != null ? Integer.parseInt(s) : a.getStock();
            v.setRemainStock(remain);
            v.setLimitPerUser(a.getLimitPerUser());
            v.setStartTime(a.getStartTime());
            v.setEndTime(a.getEndTime());
            v.setStatus(a.getStatus());
            v.setWarmedUp(a.getWarmedUp());
            String phase;
            if (a.getStatus() == null || a.getStatus() == 0) {
                phase = "DRAFT";
            } else if (a.getStatus() == 2) {
                phase = "CLOSED";
            } else if (now.isBefore(a.getStartTime())) {
                phase = "NOT_STARTED";
            } else if (now.isAfter(a.getEndTime())) {
                phase = "ENDED";
            } else if (remain <= 0) {
                phase = "SOLD_OUT";
            } else if (redis != null && infoExists != null && i < infoExists.size() && !Boolean.TRUE.equals(infoExists.get(i))) {
                phase = "NOT_WARMED";
            } else {
                phase = "ONGOING";
            }
            v.setPhase(phase);
            out.add(v);
        }
        return out;
    }

    // ---------- 订单 ----------
    public PageResult<OrderVO> myOrders(Long uid, Integer status, int page, int size) {
        Page<MallOrder> p = orderMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getUserId, uid).eq(status != null, MallOrder::getStatus, status)
                .orderByDesc(MallOrder::getCreateTime));
        return new PageResult<>(p.getTotal(), toOrderVOs(p.getRecords()));
    }

    public OrderVO myOrderDetail(Long uid, Long orderNo) {
        MallOrder o = orderMapper.selectOne(new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getOrderNo, orderNo).eq(MallOrder::getUserId, uid));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return toOrderVOs(List.of(o)).get(0);
    }

    /** 支付正价公益抢购订单（生产默认禁用 Mock 支付，须由真实支付回调推进状态）。 */
    @Transactional(rollbackFor = Exception.class)
    public void payOrder(Long uid, Long orderNo) {
        if (!allowMockPay) {
            throw new BizException(ErrorCode.SERVER_ERROR, "在线支付通道暂未配置，请联系客服完成付款");
        }
        MallOrder o = orderMapper.selectOne(new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getOrderNo, orderNo).eq(MallOrder::getUserId, uid));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int n = orderMapper.update(null, new LambdaUpdateWrapper<MallOrder>()
                .eq(MallOrder::getId, o.getId())
                .eq(MallOrder::getUserId, uid)
                .eq(MallOrder::getStatus, MallOrder.WAIT_PAY)
                .set(MallOrder::getStatus, MallOrder.PENDING_SHIP));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "当前订单状态不可支付");
        }
        messageService.send(uid, "ORDER", "公益订单支付成功", "订单 " + orderNo + " 已支付，等待救助站发货", orderNo);
    }

    /** 取消未发货/待支付公益订单，回补 DB 库存与 Redis 抢购资格。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancelOrder(Long uid, Long orderNo) {
        MallOrder o = orderMapper.selectOne(new LambdaQueryWrapper<MallOrder>()
                .eq(MallOrder::getOrderNo, orderNo).eq(MallOrder::getUserId, uid));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int n = orderMapper.update(null, new LambdaUpdateWrapper<MallOrder>()
                .eq(MallOrder::getId, o.getId())
                .eq(MallOrder::getUserId, uid)
                .in(MallOrder::getStatus, MallOrder.WAIT_PAY, MallOrder.PENDING_SHIP)
                .set(MallOrder::getStatus, MallOrder.CANCELLED));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "当前订单状态不可取消");
        }
        activityMapper.restoreStock(o.getActivityId());
        rollbackQualificationAfterCommit(o.getActivityId(), uid);
        messageService.send(uid, "ORDER", "公益订单已取消", "订单 " + orderNo + " 已取消，库存已退回", orderNo);
    }

    /** 定时任务调用：超时未支付公益订单自动关单，回补库存与 Redis 抢购资格（条件更新保证并发安全）。 */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTimeoutOrder(MallOrder o) {
        int n = orderMapper.update(null, new LambdaUpdateWrapper<MallOrder>()
                .eq(MallOrder::getId, o.getId())
                .eq(MallOrder::getStatus, MallOrder.WAIT_PAY)
                .set(MallOrder::getStatus, MallOrder.CANCELLED));
        if (n == 0) {
            return false;
        }
        activityMapper.restoreStock(o.getActivityId());
        rollbackQualificationAfterCommit(o.getActivityId(), o.getUserId());
        messageService.send(o.getUserId(), "ORDER", "公益订单超时已取消",
                "订单 " + o.getOrderNo() + " 超过 15 分钟未支付，系统已自动取消并退回名额。", o.getOrderNo());
        return true;
    }

    private void rollbackQualificationAfterCommit(Long activityId, Long userId) {
        if (flashService == null) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    flashService.rollbackQualification(activityId, userId);
                }
            });
        } else {
            flashService.rollbackQualification(activityId, userId);
        }
    }

    public void confirmReceipt(Long uid, Long orderNo) {
        int n = orderMapper.update(null, new LambdaUpdateWrapper<MallOrder>()
                .eq(MallOrder::getOrderNo, orderNo).eq(MallOrder::getUserId, uid)
                .eq(MallOrder::getStatus, MallOrder.SHIPPED).set(MallOrder::getStatus, MallOrder.DONE));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "订单当前不可确认收货");
        }
    }

    public PageResult<OrderVO> adminOrders(Integer status, String keyword, int page, int size) {
        LambdaQueryWrapper<MallOrder> w = new LambdaQueryWrapper<MallOrder>()
                .eq(status != null, MallOrder::getStatus, status).orderByDesc(MallOrder::getCreateTime);
        if (StringUtils.hasText(keyword)) {
            w.and(x -> x.like(MallOrder::getReceiver, keyword).or().like(MallOrder::getReceiverPhone, keyword)
                    .or().apply("CAST(order_no AS CHAR) LIKE {0}", "%" + keyword + "%"));
        }
        Page<MallOrder> p = orderMapper.selectPage(new Page<>(page, size), w);
        return new PageResult<>(p.getTotal(), toOrderVOs(p.getRecords()));
    }

    public OrderVO adminOrder(Long id) {
        MallOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return toOrderVOs(List.of(o)).get(0);
    }

    /** 按需查看收货人明文联系方式（仅待发货/已发货，记录审计日志）。 */
    public Map<String, String> adminContact(Long id) {
        MallOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (o.getStatus() == null || (o.getStatus() != MallOrder.PENDING_SHIP && o.getStatus() != MallOrder.SHIPPED)) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅待发货或已发货订单可查看完整联系方式");
        }
        if (auditLogService != null) {
            auditLogService.record("VIEW_ORDER_CONTACT", "mall_order:" + id, "orderNo=" + o.getOrderNo());
        }
        Map<String, String> out = new LinkedHashMap<>();
        out.put("receiver", o.getReceiver() == null ? "" : o.getReceiver());
        out.put("receiverPhone", o.getReceiverPhone() == null ? "" : o.getReceiverPhone());
        out.put("address", o.getAddress() == null ? "" : o.getAddress());
        return out;
    }

    /** 发货：仅待发货(1)可流转到已发货(2)，条件更新防并发重复发货。 */
    @Transactional(rollbackFor = Exception.class)
    public void ship(Long id, String company, String logisticsNo) {
        if (!StringUtils.hasText(company) || !StringUtils.hasText(logisticsNo)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写物流公司与物流单号");
        }
        String comp = company.trim();
        String no = logisticsNo.trim();
        if (comp.length() > 32 || no.length() > 64) {
            throw new BizException(ErrorCode.BAD_REQUEST, "物流公司或单号长度超出限制");
        }
        MallOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int n = orderMapper.update(null, new LambdaUpdateWrapper<MallOrder>()
                .eq(MallOrder::getId, id).eq(MallOrder::getStatus, MallOrder.PENDING_SHIP)
                .set(MallOrder::getStatus, MallOrder.SHIPPED).set(MallOrder::getLogisticsCompany, comp)
                .set(MallOrder::getLogisticsNo, no).set(MallOrder::getShipTime, LocalDateTime.now()));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "订单当前不可发货");
        }
        messageService.send(o.getUserId(), "ORDER", "您的公益物资已发货", "物流单号：" + no, o.getOrderNo());
    }

    private List<OrderVO> toOrderVOs(List<MallOrder> orders) {
        if (orders.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, MallProduct> prods = productMapper.selectBatchIds(
                        orders.stream().map(MallOrder::getProductId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(MallProduct::getId, x -> x));
        Map<Long, User> users = userMapper.selectBatchIds(
                        orders.stream().map(MallOrder::getUserId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(User::getId, x -> x));
        List<OrderVO> out = new ArrayList<>();
        for (MallOrder o : orders) {
            OrderVO v = new OrderVO();
            v.setOrder(o);
            v.setOrderNo(String.valueOf(o.getOrderNo()));
            v.setStatusName(FlashService.statusName(o.getStatus()));
            v.setStatusText(statusText(o.getStatus()));
            MallProduct p = prods.get(o.getProductId());
            v.setProductName(p == null ? null : p.getName());
            v.setCover(p == null ? null : p.getCover());
            User u = users.get(o.getUserId());
            v.setBuyerNickname(u == null ? null : u.getNickname());
            out.add(v);
        }
        return out;
    }

    private static String statusText(Integer s) {
        if (s == null) return "未知";
        switch (s) {
            case MallOrder.CREATING: return "异步生成中";
            case MallOrder.PENDING_SHIP: return "待发货";
            case MallOrder.SHIPPED: return "已发货";
            case MallOrder.DONE: return "已完成";
            case MallOrder.WAIT_PAY: return "待支付";
            case MallOrder.CANCELLED: return "已取消";
            default: return "创建失败";
        }
    }
}
