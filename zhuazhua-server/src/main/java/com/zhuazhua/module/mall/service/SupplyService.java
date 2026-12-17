package com.zhuazhua.module.mall.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 宠物用品售卖：普通价、按库存下单、独立订单与发货流程（区别于公益 0 元/补贴抢购）。 */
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

    // ---------- C 端商品 ----------
    /** 在售宠物用品列表：支持分类、关键词、城市（按救助站地址解析）筛选，按销量倒序。 */
    public PageResult<SupplyProductVO> page(String category, String keyword, String city, int page, int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        LambdaQueryWrapper<MallProduct> w = new LambdaQueryWrapper<MallProduct>()
                .eq(MallProduct::getStatus, 1)
                .eq(StringUtils.hasText(category), MallProduct::getCategory, category)
                .like(StringUtils.hasText(keyword), MallProduct::getName, keyword)
                .orderByDesc(MallProduct::getSales)
                .orderByDesc(MallProduct::getId);
        if (!StringUtils.hasText(city)) {
            Page<MallProduct> pg = productMapper.selectPage(new Page<>(p, s), w);
            return new PageResult<>(pg.getTotal(), toVOs(pg.getRecords()));
        }
        // 城市由救助站地址解析，无法直接 SQL 过滤：先取符合分类/关键词的在售商品，再在内存里筛选并分页。
        String c = MallService.normalizeCity(city);
        List<SupplyProductVO> all = toVOs(productMapper.selectList(w)).stream()
                .filter(v -> c.equals(v.getCity()))
                .collect(Collectors.toList());
        int total = all.size();
        int from = Math.min((p - 1) * s, total);
        int to = Math.min(from + s, total);
        return new PageResult<>(total, new ArrayList<>(all.subList(from, to)));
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
                v.setCity(MallService.cityOfAddress(sh.getAddress()));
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

    // ---------- C 端下单 ----------
    @Transactional(rollbackFor = Exception.class)
    public SupplyOrderVO buy(Long productId, Long userId, SupplyOrderForm f) {
        if (f == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写收货信息");
        }
        MallProduct p = productMapper.selectById(productId);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "商品不存在或已下架");
        }
        int qty = f.getQuantity() == null ? 1 : f.getQuantity();
        if (qty < 1 || qty > 99) {
            throw new BizException(ErrorCode.BAD_REQUEST, "购买数量需在 1~99 之间");
        }
        int stock = p.getStock() == null ? 0 : p.getStock();
        if (stock < qty) {
            throw new BizException(ErrorCode.CONFLICT, stock <= 0 ? "商品已售罄" : "库存不足，仅剩 " + stock + " 件");
        }
        // 条件更新防并发超卖：仅当库存仍充足时扣减
        int updated = productMapper.update(null, new LambdaUpdateWrapper<MallProduct>()
                .eq(MallProduct::getId, productId)
                .eq(MallProduct::getStatus, 1)
                .ge(MallProduct::getStock, qty)
                .setSql("stock = stock - " + qty + ", sales = sales + " + qty));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "库存不足，请刷新后重试");
        }
        BigDecimal amount = p.getPrice().multiply(BigDecimal.valueOf(qty)).setScale(2, RoundingMode.HALF_UP);
        SupplyOrder o = new SupplyOrder();
        o.setOrderNo(idWorker.nextId("supply"));
        o.setProductId(productId);
        o.setShelterId(p.getShelterId());
        o.setUserId(userId);
        o.setQuantity(qty);
        o.setUnitPrice(p.getPrice());
        o.setAmount(amount);
        o.setStatus(SupplyOrder.PENDING_SHIP);
        o.setReceiver(f.getReceiver());
        o.setReceiverPhone(f.getReceiverPhone());
        o.setAddress(f.getAddress());
        orderMapper.insert(o);
        messageService.send(userId, "ORDER", "宠物用品订单提交成功",
                "您已下单「" + p.getName() + "」×" + qty + "，金额 ¥" + amount.toPlainString() + "，等待救助站发货。", o.getId());
        return toOrderVOs(List.of(o)).get(0);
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
    public PageResult<SupplyOrderVO> adminOrders(Integer status, int page, int size) {
        Page<SupplyOrder> pg = orderMapper.selectPage(new Page<>(Math.max(page, 1), Math.min(Math.max(size, 1), 50)),
                new LambdaQueryWrapper<SupplyOrder>()
                        .eq(status != null, SupplyOrder::getStatus, status)
                        .orderByDesc(SupplyOrder::getCreateTime)
                        .orderByDesc(SupplyOrder::getId));
        return new PageResult<>(pg.getTotal(), toOrderVOs(pg.getRecords()));
    }

    public SupplyOrderVO adminOrder(Long id) {
        SupplyOrder o = orderMapper.selectById(id);
        if (o == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return toOrderVOs(List.of(o)).get(0);
    }

    @Transactional(rollbackFor = Exception.class)
    public void ship(Long id, String company, String logisticsNo) {
        if (!StringUtils.hasText(company) || !StringUtils.hasText(logisticsNo)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请填写物流公司与物流单号");
        }
        SupplyOrder old = orderMapper.selectById(id);
        if (old == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        int updated = orderMapper.update(null, new LambdaUpdateWrapper<SupplyOrder>()
                .eq(SupplyOrder::getId, id)
                .eq(SupplyOrder::getStatus, SupplyOrder.PENDING_SHIP)
                .set(SupplyOrder::getStatus, SupplyOrder.SHIPPED)
                .set(SupplyOrder::getLogisticsCompany, company)
                .set(SupplyOrder::getLogisticsNo, logisticsNo)
                .set(SupplyOrder::getShipTime, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException(ErrorCode.CONFLICT, "仅待发货订单可发货");
        }
        MallProduct p = productMapper.selectById(old.getProductId());
        String name = p == null ? "宠物用品" : p.getName();
        messageService.send(old.getUserId(), "ORDER", "宠物用品订单已发货",
                "您的订单「" + name + "」已发货，物流：" + company + " " + logisticsNo, old.getId());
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
            case SupplyOrder.PENDING_SHIP:
                return "待发货";
            case SupplyOrder.SHIPPED:
                return "已发货";
            case SupplyOrder.DONE:
                return "已完成";
            default:
                return "未知";
        }
    }
}
