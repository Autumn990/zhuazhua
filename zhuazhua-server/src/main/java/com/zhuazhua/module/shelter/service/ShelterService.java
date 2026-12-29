package com.zhuazhua.module.shelter.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.module.community.entity.PostReport;
import com.zhuazhua.module.community.mapper.PostReportMapper;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.entity.SupplyOrder;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.mapper.MallProductMapper;
import com.zhuazhua.module.mall.mapper.SupplyOrderMapper;
import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.entity.PetSubmission;
import com.zhuazhua.module.pet.mapper.AdoptionApplicationMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.pet.mapper.PetSubmissionMapper;
import com.zhuazhua.module.shelter.entity.DailyStat;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.DailyStatMapper;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.AuthService;
import com.zhuazhua.security.UserHolder;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/** 救助站后台：工作台 KPI、趋势/分布统计、每日归档定时任务、资料与认证管理。 */
@Slf4j
@Service
public class ShelterService {
    public static final String PV_KEY_PREFIX = "pv:shelter:";
    public static final String ARCHIVE_LOCK_PREFIX = "lock:daily_stat:archive:";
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
    @Autowired(required = false)
    private SupplyOrderMapper supplyOrderMapper;
    @Autowired(required = false)
    private PetSubmissionMapper submissionMapper;
    @Autowired(required = false)
    private AuthService authService;
    @Autowired(required = false)
    private AuditLogService auditLogService;
    @Autowired(required = false)
    private RedissonClient redisson;
    @Autowired(required = false)
    private StringRedisTemplate redis;

    public static String pvKey(Long shelterId, LocalDate date) {
        return PV_KEY_PREFIX + shelterId + ":" + date.format(DateTimeFormatter.BASIC_ISO_DATE);
    }

    /** 记录救助站相关页面浏览量（Redis 每日计数，3 天过期），失败不阻断读请求。 */
    public void recordPageView(Long shelterId) {
        if (shelterId == null || redis == null) {
            return;
        }
        try {
            String key = pvKey(shelterId, LocalDate.now());
            Long cnt = redis.opsForValue().increment(key);
            if (cnt != null && cnt == 1L) {
                redis.expire(key, Duration.ofDays(3));
            }
        } catch (Exception e) {
            log.warn("recordPageView failed for shelterId={}", shelterId, e);
        }
    }

    private Integer readPv(Long shelterId, LocalDate date) {
        if (shelterId == null || redis == null) {
            return null;
        }
        try {
            String val = redis.opsForValue().get(pvKey(shelterId, date));
            if (val == null || val.isBlank()) {
                return null;
            }
            int pv = Integer.parseInt(val.trim());
            return Math.max(pv, 0);
        } catch (Exception e) {
            log.warn("readPv failed for shelterId={} date={}", shelterId, date, e);
            return null;
        }
    }

    public Map<String, Object> dashboard() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("totalPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().ne(Pet::getStatus, 3)));
        m.put("waitingPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().eq(Pet::getStatus, 0)));
        m.put("adoptedPets", petMapper.selectCount(new LambdaQueryWrapper<Pet>().eq(Pet::getStatus, 2)));
        m.put("pendingApplications", appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>().eq(AdoptionApplication::getStatus, 0)));
        m.put("todayOrders", orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>()
                .ge(MallOrder::getCreateTime, today)
                .notIn(MallOrder::getStatus, MallOrder.FAILED, MallOrder.CANCELLED)));
        m.put("toShipOrders", orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getStatus, MallOrder.PENDING_SHIP)));
        m.put("ongoingActivities", activityMapper.selectCount(new LambdaQueryWrapper<FlashActivity>()
                .eq(FlashActivity::getStatus, 1).le(FlashActivity::getStartTime, now).ge(FlashActivity::getEndTime, now)));
        m.put("pendingReports", reportMapper.selectCount(new LambdaQueryWrapper<PostReport>().eq(PostReport::getStatus, 0)));
        if (supplyOrderMapper != null) {
            m.put("todaySupplyOrders", supplyOrderMapper.selectCount(new LambdaQueryWrapper<SupplyOrder>()
                    .ge(SupplyOrder::getCreateTime, today)
                    .ne(SupplyOrder::getStatus, SupplyOrder.CANCELLED)));
            m.put("toShipSupplyOrders", supplyOrderMapper.selectCount(new LambdaQueryWrapper<SupplyOrder>().eq(SupplyOrder::getStatus, SupplyOrder.PENDING_SHIP)));
        }
        if (submissionMapper != null) {
            Long sid = com.zhuazhua.security.UserHolder.shelterScope();
            LambdaQueryWrapper<PetSubmission> sw = new LambdaQueryWrapper<PetSubmission>()
                    .eq(PetSubmission::getStatus, PetSubmission.STATUS_PENDING);
            if (sid != null) {
                sw.eq(PetSubmission::getShelterId, sid);
            }
            m.put("pendingSubmissions", submissionMapper.selectCount(sw));
        }
        return m;
    }

    /** 每日凌晨 00:05 聚合昨日各救助站业务数据归档至 daily_stat（带 Redisson 分布式锁防多实例并发）。 */
    @Scheduled(cron = "0 5 0 * * ?")
    public void archiveYesterdayStats() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        RLock lock = null;
        boolean locked = false;
        String lockKey = ARCHIVE_LOCK_PREFIX + yesterday;
        try {
            if (redisson != null) {
                lock = redisson.getLock(lockKey);
                locked = lock.tryLock(0, 120, TimeUnit.SECONDS);
                if (!locked) {
                    log.info("skip archiveYesterdayStats, lock held by another instance: {}", lockKey);
                    return;
                }
            }
            LocalDateTime start = yesterday.atStartOfDay();
            LocalDateTime end = start.plusDays(1);
            List<Shelter> shelters = shelterMapper.selectList(null);
            for (Shelter sh : shelters) {
                try {
                    Long sid = sh.getId();
                    long newPets = petMapper.selectCount(new LambdaQueryWrapper<Pet>()
                            .eq(Pet::getShelterId, sid).ge(Pet::getCreateTime, start).lt(Pet::getCreateTime, end));
                    long newApps = appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>()
                            .eq(AdoptionApplication::getShelterId, sid).ge(AdoptionApplication::getCreateTime, start).lt(AdoptionApplication::getCreateTime, end));
                    long adopted = appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>()
                            .eq(AdoptionApplication::getShelterId, sid).eq(AdoptionApplication::getStatus, 1)
                            .ge(AdoptionApplication::getReviewTime, start).lt(AdoptionApplication::getReviewTime, end));
                    long newOrders = orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>()
                            .eq(MallOrder::getShelterId, sid)
                            .ge(MallOrder::getCreateTime, start).lt(MallOrder::getCreateTime, end)
                            .notIn(MallOrder::getStatus, MallOrder.FAILED, MallOrder.CANCELLED));
                    if (supplyOrderMapper != null) {
                        newOrders += supplyOrderMapper.selectCount(new LambdaQueryWrapper<SupplyOrder>()
                                .eq(SupplyOrder::getShelterId, sid)
                                .ge(SupplyOrder::getCreateTime, start).lt(SupplyOrder::getCreateTime, end)
                                .ne(SupplyOrder::getStatus, SupplyOrder.CANCELLED));
                    }
                    DailyStat exist = statMapper.selectOne(new LambdaQueryWrapper<DailyStat>()
                            .eq(DailyStat::getShelterId, sid).eq(DailyStat::getStatDate, yesterday));
                    DailyStat ds = exist == null ? new DailyStat() : exist;
                    ds.setShelterId(sid);
                    ds.setStatDate(yesterday);
                    ds.setNewPets((int) newPets);
                    ds.setNewApplications((int) newApps);
                    ds.setAdopted((int) adopted);
                    ds.setNewOrders((int) newOrders);
                    Integer pv = readPv(sid, yesterday);
                    if (pv != null) {
                        ds.setPageViews(pv);
                    } else if (ds.getPageViews() == null) {
                        ds.setPageViews(0);
                    }
                    if (exist == null) {
                        statMapper.insert(ds);
                    } else {
                        statMapper.updateById(ds);
                    }
                } catch (Exception e) {
                    log.error("archive daily_stat failed for shelterId={} date={}", sh.getId(), yesterday, e);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            if (locked && lock != null && lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                } catch (Exception e) {
                    log.warn("unlock {} failed", lockKey, e);
                }
            }
        }
    }

    /** 近 N 日趋势：历史取 daily_stat，缺失日期补 0，今日用实时数据覆盖（含用品订单）。 */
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
                long todayOrders = orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>()
                        .ge(MallOrder::getCreateTime, st)
                        .notIn(MallOrder::getStatus, MallOrder.FAILED, MallOrder.CANCELLED));
                if (supplyOrderMapper != null) {
                    todayOrders += supplyOrderMapper.selectCount(new LambdaQueryWrapper<SupplyOrder>()
                            .ge(SupplyOrder::getCreateTime, st)
                            .ne(SupplyOrder::getStatus, SupplyOrder.CANCELLED));
                }
                row.put("newOrders", todayOrders);
                Integer todayPv = readPv(UserHolder.shelterScope(), today);
                if (todayPv != null) {
                    row.put("pageViews", todayPv);
                }
            }
            out.add(row);
        }
        return out;
    }

    /** 类别分布：宠物物种、宠物状态、订单商品类别（合并公益订单与用品订单）。 */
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
        Map<Long, Long> productCounts = new HashMap<>();
        accumulateProductCounts(orderMapper.selectMaps(new QueryWrapper<MallOrder>()
                .select("product_id", "COUNT(*) AS cnt")
                .notIn("status", MallOrder.FAILED, MallOrder.CANCELLED)
                .groupBy("product_id")), productCounts);
        if (supplyOrderMapper != null) {
            accumulateProductCounts(supplyOrderMapper.selectMaps(new QueryWrapper<SupplyOrder>()
                    .select("product_id", "COUNT(*) AS cnt")
                    .ne("status", SupplyOrder.CANCELLED)
                    .groupBy("product_id")), productCounts);
        }
        Set<Long> pidSet = productCounts.keySet();
        Map<Long, String> cat = pidSet.isEmpty() ? Map.of() : productMapper.selectBatchIds(pidSet)
                .stream().collect(Collectors.toMap(MallProduct::getId, MallProduct::getCategory));
        Map<String, Long> cnt = new LinkedHashMap<>();
        productCounts.forEach((pid, c) -> cnt.merge(cat.getOrDefault(pid, "其他"), c, Long::sum));
        m.put("orderCategory", cnt.entrySet().stream().map(e -> {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("name", e.getKey());
            x.put("value", e.getValue());
            return x;
        }).collect(Collectors.toList()));
        return m;
    }

    private static void accumulateProductCounts(List<Map<String, Object>> rows, Map<Long, Long> target) {
        if (rows == null) {
            return;
        }
        for (Map<String, Object> r : rows) {
            if (r == null) continue;
            Object pidObj = r.containsKey("product_id") ? r.get("product_id") : r.get("PRODUCT_ID");
            Object cntObj = r.containsKey("cnt") ? r.get("cnt") : r.get("CNT");
            if (pidObj instanceof Number && cntObj instanceof Number) {
                target.merge(((Number) pidObj).longValue(), ((Number) cntObj).longValue(), Long::sum);
            }
        }
    }

    /** 与本救助站有业务往来的用户（合并领养申请、公益订单、用品订单与送养申请，限制最大返回数）。 */
    public List<User> relatedUsers(String keyword) {
        Set<Long> ids = new HashSet<>();
        appMapper.selectList(new LambdaQueryWrapper<AdoptionApplication>().select(AdoptionApplication::getUserId)
                        .groupBy(AdoptionApplication::getUserId).last("LIMIT 500"))
                .forEach(a -> { if (a.getUserId() != null) ids.add(a.getUserId()); });
        orderMapper.selectList(new LambdaQueryWrapper<MallOrder>().select(MallOrder::getUserId)
                        .groupBy(MallOrder::getUserId).last("LIMIT 500"))
                .forEach(o -> { if (o.getUserId() != null) ids.add(o.getUserId()); });
        if (supplyOrderMapper != null) {
            supplyOrderMapper.selectList(new LambdaQueryWrapper<SupplyOrder>().select(SupplyOrder::getUserId)
                            .groupBy(SupplyOrder::getUserId).last("LIMIT 500"))
                    .forEach(o -> { if (o.getUserId() != null) ids.add(o.getUserId()); });
        }
        if (submissionMapper != null) {
            Long sid = com.zhuazhua.security.UserHolder.shelterScope();
            LambdaQueryWrapper<PetSubmission> sw = new LambdaQueryWrapper<PetSubmission>()
                    .select(PetSubmission::getUserId)
                    .groupBy(PetSubmission::getUserId)
                    .last("LIMIT 500");
            if (sid != null) {
                sw.eq(PetSubmission::getShelterId, sid);
            }
            submissionMapper.selectList(sw).forEach(s -> { if (s.getUserId() != null) ids.add(s.getUserId()); });
        }
        if (ids.isEmpty()) {
            return new ArrayList<>();
        }
        return userMapper.selectList(new LambdaQueryWrapper<User>().in(User::getId, ids)
                .and(StringUtils.hasText(keyword), w -> w.like(User::getNickname, keyword).or().like(User::getPhone, keyword))
                .orderByDesc(User::getId)
                .last("LIMIT 200"));
    }

    public Shelter profile(Long shelterId) {
        Shelter s = shelterMapper.selectById(shelterId);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "救助站不存在");
        }
        return s;
    }

    public Shelter updateProfile(Long shelterId, Shelter patch) {
        if (patch == null) {
            throw new BizException("请填写救助站资料");
        }
        if (patch.getName() != null && (patch.getName().trim().isEmpty() || patch.getName().length() > 64)) {
            throw new BizException("救助站名称需为 1-64 字");
        }
        if (patch.getPhone() != null && patch.getPhone().length() > 20) {
            throw new BizException("联系电话最多 20 字");
        }
        if (patch.getAddress() != null && patch.getAddress().length() > 255) {
            throw new BizException("地址最多 255 字");
        }
        if (patch.getIntro() != null && patch.getIntro().length() > 1000) {
            throw new BizException("简介最多 1000 字");
        }
        patch.setId(shelterId);
        patch.setCertStatus(null);
        patch.setCertImage(null);
        shelterMapper.updateById(patch);
        return profile(shelterId);
    }

    /** 提交认证材料：未认证(0)/审核中(1)可提交；已认证(2)禁止直接覆写降级；强制校验私有上传路径前缀。 */
    public void submitCert(Long shelterId, String certImage) {
        if (!StringUtils.hasText(certImage)) {
            throw new BizException("请上传认证材料");
        }
        String trimmed = certImage.trim();
        if (trimmed.length() > 255) {
            throw new BizException("认证材料地址最多 255 字符");
        }
        if (!trimmed.startsWith("/admin/shelter/cert/file/")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "请通过认证上传接口提交材料图片");
        }
        Shelter current = profile(shelterId);
        if (current.getCertStatus() != null && current.getCertStatus() == 2) {
            throw new BizException(ErrorCode.CONFLICT, "该救助站已通过认证，如需变更资质请联系平台管理员");
        }
        Shelter s = new Shelter();
        s.setId(shelterId);
        s.setCertImage(trimmed);
        s.setCertStatus(1);
        shelterMapper.updateById(s);
    }

    /** 平台超管审核救助站机构认证：approve=true 仅允许审核中(1) -> 已认证(2)，false -> 未认证(0)。 */
    public void reviewCert(Long shelterId, boolean approve, String remark) {
        Shelter current = profile(shelterId);
        if (approve && (current.getCertStatus() == null || current.getCertStatus() != 1)) {
            throw new BizException(ErrorCode.CONFLICT, "仅审核中的救助站可通过认证");
        }
        int to = approve ? 2 : 0;
        Shelter s = new Shelter();
        s.setId(current.getId());
        s.setCertStatus(to);
        shelterMapper.updateById(s);
        if (auditLogService != null) {
            auditLogService.record("REVIEW_SHELTER_CERT", "shelter:" + shelterId,
                    "approve=" + approve + " remark=" + (remark == null ? "" : remark));
        }
    }

    /** 平台超管启用(1)/禁用(0)用户账号，禁用时立即吊销全部活跃 Token（禁止禁用当前登录账号）。 */
    public void updateUserStatus(Long userId, int status, String remark) {
        if (status != 0 && status != 1) {
            throw new BizException(ErrorCode.BAD_REQUEST, "状态仅支持 0(禁用) 或 1(正常)");
        }
        if (status == 0 && userId != null && userId.equals(UserHolder.userId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不可禁用当前登录账号");
        }
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        User upd = new User();
        upd.setId(userId);
        upd.setStatus(status);
        userMapper.updateById(upd);
        if (status == 0 && authService != null) {
            authService.revokeUserSessions(userId);
        }
        if (auditLogService != null) {
            auditLogService.record("UPDATE_USER_STATUS", "user:" + userId,
                    "status=" + status + " remark=" + (remark == null ? "" : remark));
        }
    }
}
