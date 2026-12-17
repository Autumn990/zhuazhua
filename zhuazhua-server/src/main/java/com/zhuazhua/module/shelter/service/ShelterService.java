package com.zhuazhua.module.shelter.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.module.community.entity.PostReport;
import com.zhuazhua.module.community.mapper.PostReportMapper;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.MallProductMapper;
import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.AdoptionApplicationMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.shelter.entity.DailyStat;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.DailyStatMapper;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 救助站后台：工作台 KPI、趋势/分布统计、资料与认证设置。查询均处于 /admin 作用域，自动限定当前救助站。 */
@Service
public class ShelterService {
    @Resource
    private PetMapper petMapper;
    @Resource
    private AdoptionApplicationMapper appMapper;
    @Resource
    private MallOrderMapper orderMapper;
    @Resource
    private FlashActivityMapper activityMapper;
    @Resource
    private MallProductMapper productMapper;
    @Resource
    private PostReportMapper reportMapper;
    @Resource
    private DailyStatMapper statMapper;
    @Resource
    private ShelterMapper shelterMapper;
    @Resource
    private UserMapper userMapper;

    public Map<String, Object> dashboard() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().ne(Pet::getStatus, 3)));
        m.put("waitingPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().eq(Pet::getStatus, 0)));
        m.put("adoptedPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().eq(Pet::getStatus, 2)));
        m.put("pendingApplications", appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>().eq(AdoptionApplication::getStatus, 0)));
        m.put("todayOrders", orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>().ge(MallOrder::getCreateTime, today)));
        m.put("toShipOrders", orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getStatus, MallOrder.PENDING_SHIP)));
        m.put("ongoingActivities", activityMapper.selectCount(new LambdaQueryWrapper<FlashActivity>()
                .eq(FlashActivity::getStatus, 1).le(FlashActivity::getStartTime, now).ge(FlashActivity::getEndTime, now)));
        m.put("pendingReports", reportMapper.selectCount(new LambdaQueryWrapper<PostReport>().eq(PostReport::getStatus, 0)));
        return m;
    }

    /** 近 N 日趋势：历史取 daily_stat，缺失日期补 0，今日用实时数据覆盖。 */
    public List<Map<String, Object>> trend(int days) {
        days = Math.max(1, Math.min(days, 90));
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);
        Map<LocalDate, DailyStat> map = statMapper.selectList(new LambdaQueryWrapper<DailyStat>()
                        .ge(DailyStat::getStatDate, from).le(DailyStat::getStatDate, today))
                .stream().collect(Collectors.toMap(DailyStat::getStatDate, x -> x, (a, b) -> a));
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = from.plusDays(i);
            DailyStat s = map.get(d);
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", d.toString());
            row.put("newPets", s == null ? 0 : s.getNewPets());
            row.put("newApplications", s == null ? 0 : s.getNewApplications());
            row.put("adopted", s == null ? 0 : s.getAdopted());
            row.put("newOrders", s == null ? 0 : s.getNewOrders());
            row.put("pageViews", s == null ? 0 : s.getPageViews());
            if (d.equals(today)) {
                LocalDateTime st = today.atStartOfDay();
                row.put("newPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().ge(Pet::getCreateTime, st)));
                row.put("newApplications", appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>().ge(AdoptionApplication::getCreateTime, st)));
                row.put("adopted", appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>()
                        .eq(AdoptionApplication::getStatus, 1).ge(AdoptionApplication::getReviewTime, st)));
                row.put("newOrders", orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>().ge(MallOrder::getCreateTime, st)));
            }
            out.add(row);
        }
        return out;
    }

    /** 类别分布：宠物物种、宠物状态、订单商品类别。 */
    public Map<String, Object> category() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("petSpecies", petMapper.selectMaps(new QueryWrapper<Pet>().select("species AS name", "COUNT(*) AS value")
                .ne("status", 3).groupBy("species")));
        List<Map<String, Object>> st = new ArrayList<>();
        String[] names = {"待领养", "审核中", "已领养"};
        for (int i = 0; i < names.length; i++) {
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("name", names[i]);
            e.put("value", petMapper.selectCount(new LambdaQueryWrapper<Pet>().eq(Pet::getStatus, i)));
            st.add(e);
        }
        m.put("petStatus", st);
        List<MallOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<MallOrder>().select(MallOrder::getProductId));
        Map<Long, String> cat = orders.isEmpty() ? Map.of() : productMapper.selectBatchIds(
                        orders.stream().map(MallOrder::getProductId).collect(Collectors.toSet()))
                .stream().collect(Collectors.toMap(MallProduct::getId, MallProduct::getCategory));
        Map<String, Long> cnt = orders.stream().collect(Collectors.groupingBy(o -> cat.getOrDefault(o.getProductId(), "其他"), Collectors.counting()));
        m.put("orderCategory", cnt.entrySet().stream().map(e -> {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("name", e.getKey());
            x.put("value", e.getValue());
            return x;
        }).collect(Collectors.toList()));
        return m;
    }

    /** 与本救助站有业务往来(申请领养/下单)的用户（A11）。 */
    public List<User> relatedUsers(String keyword) {
        Set<Long> ids = new HashSet<>();
        appMapper.selectList(new LambdaQueryWrapper<AdoptionApplication>().select(AdoptionApplication::getUserId))
                .forEach(a -> ids.add(a.getUserId()));
        orderMapper.selectList(new LambdaQueryWrapper<MallOrder>().select(MallOrder::getUserId))
                .forEach(o -> ids.add(o.getUserId()));
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        return userMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, ids)
                .and(keyword != null && !keyword.isEmpty(), w -> w.like(User::getNickname, keyword).or().like(User::getPhone, keyword))
                .orderByDesc(User::getId));
    }

    public Shelter profile(Long shelterId) {
        Shelter s = shelterMapper.selectById(shelterId);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "救助站不存在");
        }
        return s;
    }

    public Shelter updateProfile(Long shelterId, Shelter patch) {
        patch.setId(shelterId);
        patch.setCertStatus(null);
        patch.setCertImage(null);
        shelterMapper.updateById(patch);
        return profile(shelterId);
    }

    /** 提交认证材料：未认证(0)/ 被退回 -> 审核中(1)。 */
    public void submitCert(Long shelterId, String certImage) {
        if (certImage == null || certImage.isEmpty()) {
            throw new BizException("请上传认证材料");
        }
        Shelter s = new Shelter();
        s.setId(shelterId);
        s.setCertImage(certImage);
        s.setCertStatus(1);
        shelterMapper.updateById(s);
    }
}