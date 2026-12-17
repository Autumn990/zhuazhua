package com.zhuazhua.module.mall.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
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
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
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

    // ---------- 商品 ----------
    public PageResult<MallProduct> products(String category, String keyword, Integer status, int page, int size) {
        return PageResult.of(productMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<MallProduct>()
                .eq(status != null, MallProduct::getStatus, status)
                .eq(StringUtils.hasText(category), MallProduct::getCategory, category)
                .like(StringUtils.hasText(keyword), MallProduct::getName, keyword)
                .orderByDesc(MallProduct::getId)));
    }

    public MallProduct product(Long id) {
        MallProduct p = productMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在或已下架");
        }
        return p;
    }

    /** 商品分类：发布时必须选择，不限具体名称（管理端可自由输入新分类），但不可为空且最长 16 字。 */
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

    /** 商品名称：自由填写，最长 64 字（与库表 VARCHAR(64) 对齐，避免超长报数据库错误）。 */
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
        if (p.getPrice() != null && p.getPrice().signum() < 0) {
            throw new BizException("商品价格不能为负数");
        }
        if (p.getStock() != null && p.getStock() < 0) {
            throw new BizException("商品库存不能为负数");
        }
        if (p.getStock() == null) {
            p.setStock(100);
        }
        if (p.getSales() == null) {
            p.setSales(0);
        }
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
        if (p.getPrice() != null && p.getPrice().signum() < 0) {
            throw new BizException("商品价格不能为负数");
        }
        if (p.getStock() != null && p.getStock() < 0) {
            throw new BizException("商品库存不能为负数");
        }
        if (p.getSales() != null && p.getSales() < 0) {
            throw new BizException("商品销量不能为负数");
        }
        p.setShelterId(null);
        if (productMapper.updateById(p) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在");
        }
    }

    // ---------- 活动 ----------
    public List<ActivityVO> activities(boolean onlyPublished) {
        return activities(onlyPublished, null);
    }

    /**
     * 活动列表。city 为空时保持原顺序（按开始时间倒序）；
     * 传入城市时仅返回该城市救助站的活动，并让「进行中」优先、「待开始」次之，便于首页轮播展示。
     */
    public List<ActivityVO> activities(boolean onlyPublished, String city) {
        List<FlashActivity> list = activityMapper.selectList(new LambdaQueryWrapper<FlashActivity>()
                .eq(onlyPublished, FlashActivity::getStatus, 1).orderByDesc(FlashActivity::getStartTime));
        List<ActivityVO> vos = toVOs(list);
        if (!StringUtils.hasText(city)) {
            return vos;
        }
        String c = normalizeCity(city);
        return vos.stream()
                .filter(v -> c.equals(v.getCity()))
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

    /** 兼容前端城市选择器的「XX」与历史数据里的「XX市」写法。 */
    static String normalizeCity(String city) {
        String s = city == null ? "" : city.trim();
        return s.endsWith("市") ? s.substring(0, s.length() - 1) : s;
    }

    /** 从救助站地址解析城市简称：如「武汉市洪山区…」→「武汉」、「北京市朝阳区…」→「北京」。 */
    static String cityOfAddress(String address) {
        if (!StringUtils.hasText(address)) {
            return null;
        }
        String s = address.trim();
        int prov = s.indexOf('省');
        if (prov >= 0 && prov < s.length() - 1) {
            s = s.substring(prov + 1);
        } else {
            int auto = s.indexOf("自治区");
            if (auto >= 0 && auto < s.length() - 3) {
                s = s.substring(auto + 3);
            }
        }
        int city = s.indexOf('市');
        if (city >= 1 && city <= 8) {
            return s.substring(0, city);
        }
        int zz = s.indexOf("自治州");
        if (zz >= 1 && zz <= 6) {
            return s.substring(0, zz);
        }
        int dq = s.indexOf("地区");
        if (dq >= 1 && dq <= 6) {
            return s.substring(0, dq);
        }
        return null;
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
        if (old.getWarmedUp() == 1) {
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
            // 关闭活动时清除全部预热数据，防止仍可抢购下单
            redis.delete(List.of(FlashService.stockKey(id), FlashService.infoKey(id), FlashService.usersKey(id)));
        }
    }

    private void check(ActivityForm f) {
        if (!f.getEndTime().isAfter(f.getStartTime())) {
            throw new BizException("结束时间必须晚于开始时间");
        }
    }

    private void fill(FlashActivity a, ActivityForm f) {
        a.setTitle(f.getTitle());
        a.setProductId(f.getProductId());
        a.setFlashPrice(f.getFlashPrice());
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
        LocalDateTime now = LocalDateTime.now();
        List<ActivityVO> out = new ArrayList<>();
        for (FlashActivity a : list) {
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
                v.setCover(p.getCover());
                v.setOriginalPrice(p.getPrice());
            }
            v.setFlashPrice(a.getFlashPrice());
            v.setTotalStock(a.getTotalStock());
            String s = redis.opsForValue().get(FlashService.stockKey(a.getId()));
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

    /** 发货：仅待发货(1)可流转到已发货(2)，条件更新防并发重复发货。 */
    public void ship(Long id, String company, String logisticsNo) {
        if (!StringUtils.hasText(logisticsNo)) {
            throw new BizException("请填写物流单号");
        }
        MallOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int n = orderMapper.update(null, new LambdaUpdateWrapper<MallOrder>()
                .eq(MallOrder::getId, id).eq(MallOrder::getStatus, MallOrder.PENDING_SHIP)
                .set(MallOrder::getStatus, MallOrder.SHIPPED).set(MallOrder::getLogisticsCompany, company)
                .set(MallOrder::getLogisticsNo, logisticsNo).set(MallOrder::getShipTime, LocalDateTime.now()));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "订单当前不可发货");
        }
        messageService.send(o.getUserId(), "ORDER", "您的公益物资已发货", "物流单号：" + logisticsNo, o.getOrderNo());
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
        String[] names = {"CREATING", "PENDING_SHIP", "SHIPPED", "DONE", "FAILED"};
        List<OrderVO> out = new ArrayList<>();
        for (MallOrder o : orders) {
            OrderVO v = new OrderVO();
            v.setOrder(o);
            v.setOrderNo(String.valueOf(o.getOrderNo()));
            v.setStatusName(names[o.getStatus()]);
            MallProduct p = prods.get(o.getProductId());
            v.setProductName(p == null ? null : p.getName());
            v.setCover(p == null ? null : p.getCover());
            User u = users.get(o.getUserId());
            v.setBuyerNickname(u == null ? null : u.getNickname());
            out.add(v);
        }
        return out;
    }
}