package com.zhuazhua.module.mall.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.CityUtils;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.RedisIdWorker;
import com.zhuazhua.module.mall.dto.SupplyOrderForm;
import com.zhuazhua.module.mall.dto.SupplyOrderVO;
import com.zhuazhua.module.mall.dto.SupplyProductVO;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.entity.SupplyOrder;
import com.zhuazhua.module.mall.mapper.MallProductMapper;
import com.zhuazhua.module.mall.mapper.SupplyOrderMapper;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 宠物用品售卖：正价订单进入待支付(0)，0元商品直接待发货(1)，支持支付与取消回补库存。 */
@Service
public class SupplyService {
    @Resource
    private MallProductMapper productMapper;
    @Resource
    private SupplyOrderMapper orderMapper;
    @Resource
    private ShelterMapper shelterMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private RedisIdWorker idWorker;
    @Resource
    private MessageService messageService;
    @Autowired(required = false)
    private AuditLogService auditLogService;
    @Value("${zhuazhua.pay.allow-mock-pay:false}")
    private boolean allowMockPay;

    // ---------- C 端商品 ----------
    public List<String> categories() {
        return productMapper.selectList(new LambdaQueryWrapper<MallProduct>()
                        .select(MallProduct::getCategory)
                        .eq(MallProduct::getStatus, 1)
                        .groupBy(MallProduct::getCategory))
                .stream()
                .map(MallProduct::getCategory)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
    }

    /** 在售宠物用品列表：城市筛选下沉为先查同城 shelterId 再走 SQL 分页，消除全表内存分页。 */
    public PageResult<SupplyProductVO> page(String category, String keyword, String city, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        LambdaQueryWrapper<MallProduct> w = new LambdaQueryWrapper<MallProduct>()
                .eq(MallProduct::getStatus, 1)
                .eq(StringUtils.hasText(category), MallProduct::getCategory, category)
                .like(StringUtils.hasText(keyword), MallProduct::getName, keyword)
                .orderByDesc(MallProduct::getSales)
                .orderByDesc(MallProduct::getId);
        if (StringUtils.hasText(city)) {
            String c = CityUtils.normalize(city);
            List<Long> shelterIds = shelterMapper.selectList(null).stream()
                    .filter(sh -> c.equals(CityUtils.cityOfAddress(sh.getAddress())))
                    .map(Shelter::getId)
                    .collect(Collectors.toList());
            if (shelterIds.isEmpty()) {
                return new PageResult<>(0, new ArrayList<>());
            }
            w.in(MallProduct::getShelterId, shelterIds);
        }
        Page<MallProduct> pg = productMapper.selectPage(new Page<>(p, s), w);
        return new PageResult<>(pg.getTotal(), toVOs(pg.getRecords()));
    }

    public SupplyProductVO detail(Long id) {
        MallProduct p = productMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在或已下架");
        }
        return toVOs(List.of(p)).get(0);
    }

    private List<SupplyProductVO> toVOs(List<MallProduct> list) {
        if (list.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> shelterIds = list.stream().map(MallProduct::getShelterId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Shelter> shelters = shelterIds.isEmpty() ? Collections.emptyMap()
                : shelterMapper.selectBatchIds(shelterIds).stream().collect(Collectors.toMap(Shelter::getId, x -> x));
        List<SupplyProductVO> out = new ArrayList<>();
        for (MallProduct p : list) {
            SupplyProductVO v = new SupplyProductVO();
            v.setId(p.getId());
            v.setShelterId(p.getShelterId());
            Shelter sh = shelters.get(p.getShelterId());
            if (sh != null) {
                v.setShelterName(sh.getName());
                v.setCity(CityUtils.cityOfAddress(sh.getAddress()));
            }
            v.setName(p.getName());
            v.setCategory(p.getCategory());
            v.setPrice(p.getPrice());
            v.setCover(p.getCover());
            v.setDetail(p.getDetail());
            v.setStock(p.getStock() == null ? 0 : p.getStock());
            v.setSales(p.getSales() == null ? 0 : p.getSales());
            try {
                v.setImages(StringUtils.hasText(p.getImagesJson())
                        ? JSONUtil.toList(p.getImagesJson(), String.class) : new ArrayList<>());
            } catch (Exception e) {
                v.setImages(new ArrayList<>());
            }
            out.add(v);
        }
        return out;
    }

    // ---------- C 端下单 / 支付 / 取消 ----------
    @Transactional(rollbackFor = Exception.class)
    public SupplyOrderVO buy(Long productId, Long userId, SupplyOrderForm f) {
        if (f == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写收货信息");
        }
        MallProduct p = productMapper.selectById(productId);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在或已下架");
        }
        BigDecimal unitPrice = p.getPrice() == null ? BigDecimal.ZERO : p.getPrice();
        if (unitPrice.signum() < 0) {
            throw new BizException(ErrorCode.SERVER_ERROR, "商品价格异常，暂不可购买");
        }
        int qty = f.getQuantity() == null ? 1 : f.getQuantity();
        if (qty < 1 || qty > 99) {
            throw new BizException(ErrorCode.BAD_REQUEST, "购买数量需在 1~99 之间");
        }
        int stock = p.getStock() == null ? 0 : p.getStock();
        if (stock < qty) {
            throw new BizException(ErrorCode.CONFLICT, stock <= 0 ? "商品已售罄" : "库存不足，仅剩 " + stock + " 件");
        }
        int updated = productMapper.update(null, new LambdaUpdateWrapper<MallProduct>()
                .eq(MallProduct::getId, productId)
                .eq(MallProduct::getStatus, 1)
                .ge(MallProduct::getStock, qty)
                .setSql("stock = stock - " + qty + ", sales = sales + " + qty));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "库存不足，请刷新后重试");
        }
        BigDecimal amount = unitPrice.multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
        boolean needPay = amount.compareTo(BigDecimal.ZERO) > 0;
        SupplyOrder o = new SupplyOrder();
        o.setOrderNo(idWorker.nextId("supply"));
        o.setProductId(productId);
        o.setShelterId(p.getShelterId());
        o.setUserId(userId);
        o.setQuantity(qty);
        o.setUnitPrice(unitPrice);
        o.setAmount(amount);
        o.setStatus(needPay ? SupplyOrder.WAIT_PAY : SupplyOrder.PENDING_SHIP);
        o.setReceiver(f.getReceiver());
        o.setReceiverPhone(f.getReceiverPhone());
        o.setAddress(f.getAddress());
        orderMapper.insert(o);
        // 统一使用 orderNo 作为站内信 refId（与公益订单一致）
        messageService.send(userId, "ORDER", needPay ? "宠物用品订单待支付" : "宠物用品订单提交成功",
                needPay
                        ? "您已下单「" + p.getName() + "」×" + qty + "，金额 ¥" + amount.toPlainString() + "，请及时完成支付。"
                        : "您已下单「" + p.getName() + "」×" + qty + "，金额 ¥" + amount.toPlainString() + "，等待救助站发货。",
                o.getOrderNo());
        return toOrderVOs(List.of(o)).get(0);
    }

    /** 支付待支付用品订单（生产默认禁用 Mock 支付，防止绕过真实支付渠道）。 */
    @Transactional(rollbackFor = Exception.class)
    public void pay(Long userId, Long orderNo) {
        if (!allowMockPay) {
            throw new BizException(ErrorCode.SERVER_ERROR, "在线支付通道暂未配置，请联系救助站确认付款");
        }
        SupplyOrder o = orderMapper.selectOne(new LambdaQueryWrapper<SupplyOrder>()
                .eq(SupplyOrder::getOrderNo, orderNo).eq(SupplyOrder::getUserId, userId));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<SupplyOrder>()
                .eq(SupplyOrder::getId, o.getId())
                .eq(SupplyOrder::getUserId, userId)
                .eq(SupplyOrder::getStatus, SupplyOrder.WAIT_PAY)
                .set(SupplyOrder::getStatus, SupplyOrder.PENDING_SHIP));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "当前订单状态不可支付");
        }
        messageService.send(userId, "ORDER", "宠物用品订单支付成功",
                "您的订单 " + orderNo + " 已支付成功，等待救助站发货。", orderNo);
    }

    /** 取消待支付/待发货订单，同事务原子回补库存与扣减销量。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long userId, Long orderNo) {
        SupplyOrder o = orderMapper.selectOne(new LambdaQueryWrapper<SupplyOrder>()
                .eq(SupplyOrder::getOrderNo, orderNo).eq(SupplyOrder::getUserId, userId));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<SupplyOrder>()
                .eq(SupplyOrder::getId, o.getId())
                .eq(SupplyOrder::getUserId, userId)
                .in(SupplyOrder::getStatus, SupplyOrder.WAIT_PAY, SupplyOrder.PENDING_SHIP)
                .set(SupplyOrder::getStatus, SupplyOrder.CANCELLED));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "当前订单状态不可取消");
        }
        int qty = o.getQuantity() == null ? 0 : o.getQuantity();
        if (qty > 0) {
            productMapper.update(null, new LambdaUpdateWrapper<MallProduct>()
                    .eq(MallProduct::getId, o.getProductId())
                    .setSql("stock = stock + " + qty + ", sales = GREATEST(sales - " + qty + ", 0)"));
        }
        messageService.send(userId, "ORDER", "宠物用品订单已取消",
                "您的订单 " + orderNo + " 已取消，库存已退回。", orderNo);
    }

    /** 定时任务调用：超时未支付用品订单自动关单并回补库存（条件更新保证幂等与并发安全）。 */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTimeoutOrder(SupplyOrder o) {
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<SupplyOrder>()
                .eq(SupplyOrder::getId, o.getId())
                .eq(SupplyOrder::getStatus, SupplyOrder.WAIT_PAY)
                .set(SupplyOrder::getStatus, SupplyOrder.CANCELLED));
        if (updated == 0) {
            return false;
        }
        int qty = o.getQuantity() == null ? 0 : o.getQuantity();
        if (qty > 0) {
            productMapper.update(null, new LambdaUpdateWrapper<MallProduct>()
                    .eq(MallProduct::getId, o.getProductId())
                    .setSql("stock = stock + " + qty + ", sales = GREATEST(sales - " + qty + ", 0)"));
        }
        messageService.send(o.getUserId(), "ORDER", "宠物用品订单超时已取消",
                "您的订单 " + o.getOrderNo() + " 超过 15 分钟未支付，系统已自动取消并退回库存。", o.getOrderNo());
        return true;
    }

    public PageResult<SupplyOrderVO> myOrders(Long userId, Integer status, int page, int size) {
        Page<SupplyOrder> pg = orderMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 50)),
                new LambdaQueryWrapper<SupplyOrder>()
                        .eq(SupplyOrder::getUserId, userId)
                        .eq(status != null, SupplyOrder::getStatus, status)
                        .orderByDesc(SupplyOrder::getCreateTime)
                        .orderByDesc(SupplyOrder::getId));
        return new PageResult<>(pg.getTotal(), toOrderVOs(pg.getRecords()));
    }

    public SupplyOrderVO myOrder(Long userId, Long orderNo) {
        SupplyOrder o = orderMapper.selectOne(new LambdaQueryWrapper<SupplyOrder>()
                .eq(SupplyOrder::getOrderNo, orderNo).eq(SupplyOrder::getUserId, userId));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return toOrderVOs(List.of(o)).get(0);
    }

    public void confirm(Long userId, Long orderNo) {
        SupplyOrder o = orderMapper.selectOne(new LambdaQueryWrapper<SupplyOrder>()
                .eq(SupplyOrder::getOrderNo, orderNo).eq(SupplyOrder::getUserId, userId));
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<SupplyOrder>()
                .eq(SupplyOrder::getId, o.getId())
                .eq(SupplyOrder::getUserId, userId)
                .eq(SupplyOrder::getStatus, SupplyOrder.SHIPPED)
                .set(SupplyOrder::getStatus, SupplyOrder.DONE));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "当前订单状态不可确认收货");
        }
    }

    // ---------- 后台订单 ----------
    public PageResult<SupplyOrderVO> adminOrders(Integer status, String keyword, int page, int size) {
        LambdaQueryWrapper<SupplyOrder> w = new LambdaQueryWrapper<SupplyOrder>()
                .eq(status != null, SupplyOrder::getStatus, status)
                .orderByDesc(SupplyOrder::getCreateTime)
                .orderByDesc(SupplyOrder::getId);
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            w.and(x -> x.like(SupplyOrder::getReceiver, kw)
                    .or().like(SupplyOrder::getReceiverPhone, kw)
                    .or().apply("CAST(order_no AS CHAR) LIKE {0}", "%" + kw + "%"));
        }
        Page<SupplyOrder> pg = orderMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 50)), w);
        return new PageResult<>(pg.getTotal(), toOrderVOs(pg.getRecords()));
    }

    public SupplyOrderVO adminOrder(Long id) {
        SupplyOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return toOrderVOs(List.of(o)).get(0);
    }

    /** 按需查看用品订单收货人明文联系方式（仅待发货/已发货，记录审计日志）。 */
    public Map<String, String> adminContact(Long id) {
        SupplyOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        if (o.getStatus() == null || (o.getStatus() != SupplyOrder.PENDING_SHIP && o.getStatus() != SupplyOrder.SHIPPED)) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅待发货或已发货订单可查看完整联系方式");
        }
        if (auditLogService != null) {
            auditLogService.record("VIEW_SUPPLY_ORDER_CONTACT", "supply_order:" + id, "orderNo=" + o.getOrderNo());
        }
        Map<String, String> out = new LinkedHashMap<>();
        out.put("receiver", o.getReceiver() == null ? "" : o.getReceiver());
        out.put("receiverPhone", o.getReceiverPhone() == null ? "" : o.getReceiverPhone());
        out.put("address", o.getAddress() == null ? "" : o.getAddress());
        return out;
    }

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
        SupplyOrder old = orderMapper.selectById(id);
        if (old == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<SupplyOrder>()
                .eq(SupplyOrder::getId, id)
                .eq(SupplyOrder::getStatus, SupplyOrder.PENDING_SHIP)
                .set(SupplyOrder::getStatus, SupplyOrder.SHIPPED)
                .set(SupplyOrder::getLogisticsCompany, comp)
                .set(SupplyOrder::getLogisticsNo, no)
                .set(SupplyOrder::getShipTime, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "仅待发货订单可发货");
        }
        MallProduct p = productMapper.selectById(old.getProductId());
        String name = p == null ? "宠物用品" : p.getName();
        messageService.send(old.getUserId(), "ORDER", "宠物用品订单已发货",
                "您的订单「" + name + "」已发货，物流：" + comp + " " + no, old.getOrderNo());
    }

    private List<SupplyOrderVO> toOrderVOs(List<SupplyOrder> list) {
        if (list.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> productIds = list.stream().map(SupplyOrder::getProductId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> shelterIds = list.stream().map(SupplyOrder::getShelterId).filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> userIds = list.stream().map(SupplyOrder::getUserId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, MallProduct> products = productIds.isEmpty() ? Collections.emptyMap()
                : productMapper.selectBatchIds(productIds).stream().collect(Collectors.toMap(MallProduct::getId, x -> x));
        Map<Long, Shelter> shelters = shelterIds.isEmpty() ? Collections.emptyMap()
                : shelterMapper.selectBatchIds(shelterIds).stream().collect(Collectors.toMap(Shelter::getId, x -> x));
        Map<Long, User> users = userIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getId, x -> x));
        List<SupplyOrderVO> out = new ArrayList<>();
        for (SupplyOrder o : list) {
            SupplyOrderVO v = new SupplyOrderVO();
            v.setId(o.getId());
            v.setOrderNo(String.valueOf(o.getOrderNo()));
            v.setProductId(o.getProductId());
            MallProduct p = products.get(o.getProductId());
            if (p != null) {
                v.setProductName(p.getName());
                v.setCover(p.getCover());
            }
            v.setShelterId(o.getShelterId());
            Shelter sh = shelters.get(o.getShelterId());
            if (sh != null) {
                v.setShelterName(sh.getName());
            }
            v.setUserId(o.getUserId());
            User u = users.get(o.getUserId());
            if (u != null) {
                v.setBuyerNickname(u.getNickname());
            }
            v.setQuantity(o.getQuantity());
            v.setUnitPrice(o.getUnitPrice());
            v.setAmount(o.getAmount());
            v.setStatus(o.getStatus());
            v.setStatusName(statusName(o.getStatus()));
            v.setReceiver(o.getReceiver());
            v.setReceiverPhone(o.getReceiverPhone());
            v.setAddress(o.getAddress());
            v.setLogisticsCompany(o.getLogisticsCompany());
            v.setLogisticsNo(o.getLogisticsNo());
            v.setShipTime(o.getShipTime());
            v.setCreateTime(o.getCreateTime());
            out.add(v);
        }
        return out;
    }

    private static String statusName(Integer s) {
        if (s == null) return "";
        switch (s) {
            case SupplyOrder.WAIT_PAY:
                return "待支付";
            case SupplyOrder.PENDING_SHIP:
                return "待发货";
            case SupplyOrder.SHIPPED:
                return "已发货";
            case SupplyOrder.DONE:
                return "已完成";
            case SupplyOrder.CANCELLED:
                return "已取消";
            default:
                return "未知";
        }
    }
}
