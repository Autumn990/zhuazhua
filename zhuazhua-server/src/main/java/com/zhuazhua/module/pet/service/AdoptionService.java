package com.zhuazhua.module.pet.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.cache.CacheClient;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.RedisIdWorker;
import com.zhuazhua.module.pet.dto.AdoptForm;
import com.zhuazhua.module.pet.dto.AdoptionVO;
import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.ApplicationTimeline;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.AdoptionApplicationMapper;
import com.zhuazhua.module.pet.mapper.ApplicationTimelineMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 领养申请全流程。宠物状态：0待领养 1审核中 2已领养 3下架；申请状态：0待审核 1通过 2驳回 3已取消。 */
@Service
public class AdoptionService {
    @Resource
    private AdoptionApplicationMapper appMapper;
    @Resource
    private ApplicationTimelineMapper timelineMapper;
    @Resource
    private PetMapper petMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private MessageService messageService;
    @Resource
    private CacheClient cacheClient;
    @Resource
    private RedisIdWorker idWorker;
    @Autowired(required = false)
    private ShelterMapper shelterMapper;
    @Autowired(required = false)
    private AuditLogService auditLogService;

    private void timeline(Long appId, String node, String remark) {
        ApplicationTimeline t = new ApplicationTimeline();
        t.setApplicationId(appId);
        t.setNode(node);
        t.setRemark(remark);
        timelineMapper.insert(t);
    }

    /** 宠物状态条件更新(from -> to)，影响行数为 0 表示状态已被他人改变。 */
    private int movePet(Long petId, int from, int to) {
        int n = petMapper.update(null, new LambdaUpdateWrapper<Pet>()
                .eq(Pet::getId, petId).eq(Pet::getStatus, from).set(Pet::getStatus, to));
        cacheClient.deleteAfterCommit(PetService.CACHE_PREFIX + petId);
        return n;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long submit(Long uid, AdoptForm f) {
        Pet pet = petMapper.selectById(f.getPetId());
        if (pet == null || pet.getStatus() == PetService.STATUS_OFFLINE) {
            throw new BizException(ErrorCode.NOT_FOUND, "宠物不存在或已下架");
        }
        if (pet.getSource() != null && pet.getSource() == 1 && uid.equals(pet.getOwnerUserId())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "不能申请领养自己送养的宠物");
        }
        Long dup = appMapper.selectCount(new LambdaQueryWrapper<AdoptionApplication>()
                .eq(AdoptionApplication::getUserId, uid).eq(AdoptionApplication::getPetId, f.getPetId())
                .eq(AdoptionApplication::getStatus, 0));
        if (dup > 0) {
            throw new BizException(ErrorCode.CONFLICT, "您已提交过该宠物的领养申请，请等待审核");
        }
        // 待领养(0) -> 审核中(1) 条件更新，并发下只有一个申请人能锁定宠物
        if (movePet(f.getPetId(), 0, 1) == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该宠物正在审核中或已被领养");
        }
        AdoptionApplication a = new AdoptionApplication();
        a.setAppNo("AD" + idWorker.nextId("adopt"));
        a.setPetId(pet.getId());
        a.setShelterId(pet.getShelterId());
        a.setUserId(uid);
        a.setRealName(f.getRealName());
        a.setPhone(f.getPhone());
        a.setCity(f.getCity());
        a.setOccupation(f.getOccupation());
        a.setHousing(f.getHousing());
        a.setHasExperience(f.getHasExperience());
        a.setFamilyAgree(f.getFamilyAgree());
        a.setReason(f.getReason());
        a.setStatus(0);
        appMapper.insert(a);
        timeline(a.getId(), "提交申请", "您已提交「" + pet.getName() + "」的领养申请");
        timeline(a.getId(), "救助站审核中", "救助站将在 3 个工作日内审核");
        messageService.send(uid, "ADOPTION", "领养申请已提交", "您对「" + pet.getName() + "」的领养申请已提交，请等待审核", a.getId());
        return a.getId();
    }

    public List<AdoptionVO> mine(Long uid) {
        List<AdoptionApplication> apps = appMapper.selectList(new LambdaQueryWrapper<AdoptionApplication>()
                .eq(AdoptionApplication::getUserId, uid).orderByDesc(AdoptionApplication::getCreateTime).last("LIMIT 100"));
        return toVOs(apps, false);
    }

    public AdoptionVO detailForUser(Long id, Long uid) {
        AdoptionApplication a = appMapper.selectById(id);
        if (a == null || !a.getUserId().equals(uid)) {
            throw new BizException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        return toVOs(List.of(a), true).get(0);
    }

    /** 用户主动撤回待审核申请：0->3，同时释放宠物锁定 1->0 并删缓存。 */
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id, Long uid) {
        AdoptionApplication a = appMapper.selectById(id);
        if (a == null || !a.getUserId().equals(uid)) {
            throw new BizException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        int n = appMapper.update(null, new LambdaUpdateWrapper<AdoptionApplication>()
                .eq(AdoptionApplication::getId, id).eq(AdoptionApplication::getUserId, uid)
                .eq(AdoptionApplication::getStatus, 0).set(AdoptionApplication::getStatus, 3));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "仅待审核状态的申请可撤回");
        }
        if (movePet(a.getPetId(), 1, 0) == 0) {
            throw new BizException(ErrorCode.CONFLICT, "宠物状态已变更，无法撤回该申请");
        }
        timeline(id, "用户取消申请", "申请人已主动撤回本次领养申请");
    }

    // ---------------- 后台 ----------------

    public PageResult<AdoptionVO> adminPage(Integer status, String keyword, int page, int size) {
        Page<AdoptionApplication> p = appMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<AdoptionApplication>()
                .eq(status != null, AdoptionApplication::getStatus, status)
                .and(StringUtils.hasText(keyword), w -> w.like(AdoptionApplication::getRealName, keyword)
                        .or().like(AdoptionApplication::getAppNo, keyword).or().like(AdoptionApplication::getPhone, keyword))
                .orderByDesc(AdoptionApplication::getCreateTime));
        return new PageResult<>(p.getTotal(), toVOs(p.getRecords(), false));
    }

    public AdoptionVO adminDetail(Long id) {
        AdoptionApplication a = appMapper.selectById(id);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        return toVOs(List.of(a), true).get(0);
    }

    /** 按需查看领养人完整联系方式（带租户隔离、状态校验与审计日志）。 */
    public Map<String, String> adminContact(Long id) {
        AdoptionApplication a = appMapper.selectById(id);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        if (a.getStatus() == null || (a.getStatus() != 0 && a.getStatus() != 1)) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅待审核或已通过的申请可查看完整联系方式");
        }
        if (auditLogService != null) {
            auditLogService.record("VIEW_ADOPTION_CONTACT", "adoption:" + id, "appNo=" + a.getAppNo());
        }
        Map<String, String> out = new LinkedHashMap<>();
        out.put("realName", a.getRealName() == null ? "" : a.getRealName());
        out.put("phone", a.getPhone() == null ? "" : a.getPhone());
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public void approve(Long id, Long reviewerId) {
        AdoptionApplication a = review(id, reviewerId, 1, null);
        if (movePet(a.getPetId(), 1, 2) == 0) {
            throw new BizException(ErrorCode.CONFLICT, "宠物状态已变更，无法通过该申请");
        }
        timeline(id, "审核通过", "恭喜！救助站已通过您的申请，请与救助站联系办理领养手续");
        messageService.send(a.getUserId(), "ADOPTION", "领养申请已通过", "您的领养申请 " + a.getAppNo() + " 已通过审核", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, Long reviewerId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException("请填写驳回原因");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 500) {
            throw new BizException("驳回原因最多 500 字");
        }
        AdoptionApplication a = review(id, reviewerId, 2, trimmed);
        if (movePet(a.getPetId(), 1, 0) == 0) {
            throw new BizException(ErrorCode.CONFLICT, "宠物状态已变更，无法驳回该申请");
        }
        timeline(id, "审核驳回", trimmed);
        messageService.send(a.getUserId(), "ADOPTION", "领养申请未通过", "您的领养申请 " + a.getAppNo() + " 未通过：" + trimmed, id);
    }

    /** 审核：仅待审核(0)可流转；appMapper 在 /admin 请求内自动附带 shelter_id，越权申请读取不到 -> 404。 */
    private AdoptionApplication review(Long id, Long reviewerId, int to, String reason) {
        AdoptionApplication a = appMapper.selectById(id);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        int n = appMapper.update(null, new LambdaUpdateWrapper<AdoptionApplication>()
                .eq(AdoptionApplication::getId, id).eq(AdoptionApplication::getStatus, 0)
                .set(AdoptionApplication::getStatus, to).set(AdoptionApplication::getRejectReason, reason)
                .set(AdoptionApplication::getReviewerId, reviewerId).set(AdoptionApplication::getReviewTime, LocalDateTime.now()));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该申请已被处理");
        }
        return a;
    }

    private List<AdoptionVO> toVOs(List<AdoptionApplication> apps, boolean withTimeline) {
        if (apps.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> petIds = apps.stream().map(AdoptionApplication::getPetId).collect(Collectors.toSet());
        Map<Long, Pet> pets = petMapper.selectBatchIds(petIds).stream().collect(Collectors.toMap(Pet::getId, x -> x));
        Set<Long> uids = apps.stream().map(AdoptionApplication::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = userMapper.selectBatchIds(uids).stream().collect(Collectors.toMap(User::getId, x -> x));
        Map<Long, Shelter> shelters = Collections.emptyMap();
        if (shelterMapper != null) {
            Set<Long> sids = apps.stream().map(AdoptionApplication::getShelterId).filter(Objects::nonNull).collect(Collectors.toSet());
            if (!sids.isEmpty()) {
                shelters = shelterMapper.selectBatchIds(sids).stream().collect(Collectors.toMap(Shelter::getId, x -> x));
            }
        }
        List<AdoptionVO> out = new ArrayList<>();
        for (AdoptionApplication a : apps) {
            AdoptionVO v = new AdoptionVO();
            v.setApplication(a);
            Pet p = pets.get(a.getPetId());
            v.setPetId(a.getPetId());
            v.setPetName(p == null ? null : p.getName());
            v.setPetCover(p == null ? null : p.getCover());
            Shelter sh = shelters.get(a.getShelterId());
            v.setShelterName(sh == null ? null : sh.getName());
            User u = users.get(a.getUserId());
            v.setApplicantNickname(u == null ? null : u.getNickname());
            if (withTimeline) {
                v.setTimeline(timelineMapper.selectList(new LambdaQueryWrapper<ApplicationTimeline>()
                        .eq(ApplicationTimeline::getApplicationId, a.getId()).orderByAsc(ApplicationTimeline::getId)));
            }
            out.add(v);
        }
        return out;
    }
}
