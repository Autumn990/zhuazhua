package com.zhuazhua.module.pet.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.cache.CacheClient;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.CityUtils;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.pet.dto.PetQuery;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.entity.PetFavorite;
import com.zhuazhua.module.pet.mapper.PetFavoriteMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.shelter.service.ShelterService;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.security.UserHolder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@Service
public class PetService {
    public static final String CACHE_PREFIX = "cache:pet:";
    /** 宠物状态：0待领养 1审核中 2已领养 3已下架 */
    public static final int STATUS_WAITING = 0;
    public static final int STATUS_REVIEWING = 1;
    public static final int STATUS_ADOPTED = 2;
    public static final int STATUS_OFFLINE = 3;

    @Resource
    private CacheClient cacheClient;
    @Resource
    private PetMapper petMapper;
    @Resource
    private UserMapper userMapper;
    @Autowired(required = false)
    private ShelterMapper shelterMapper;
    @Autowired(required = false)
    private PetFavoriteMapper favoriteMapper;
    @Autowired(required = false)
    private ShelterService shelterService;

    /** C 端宠物详情：Redis 缓存 + 空值防穿透 + 互斥锁防击穿；站点信息与当前用户收藏态实时补全。 */
    public Pet getDetail(Long id) {
        Pet pet = cacheClient.queryWithMutex(CACHE_PREFIX, id, Pet.class, petMapper::selectById, 30, TimeUnit.MINUTES);
        if (pet == null || pet.getStatus() != null && pet.getStatus() == STATUS_OFFLINE) {
            throw new BizException(ErrorCode.NOT_FOUND, "宠物不存在或已下架");
        }
        // 个人送养：补充发布人昵称/头像（不写入共享缓存）
        if (pet.getSource() != null && pet.getSource() == 1 && pet.getOwnerUserId() != null && userMapper != null) {
            User owner = userMapper.selectById(pet.getOwnerUserId());
            if (owner != null) {
                pet.setPublisherName(owner.getNickname());
                pet.setPublisherAvatar(owner.getAvatar());
            }
        }
        // 补充所属救助站真实名称与地址
        if (shelterMapper != null && pet.getShelterId() != null) {
            Shelter sh = shelterMapper.selectById(pet.getShelterId());
            if (sh != null) {
                pet.setShelterName(sh.getName());
                pet.setShelterAddress(sh.getAddress());
                pet.setShelterCity(CityUtils.cityOfAddress(sh.getAddress()));
                pet.setShelterCertStatus(sh.getCertStatus());
            }
        }
        // 补充当前登录用户的收藏态（不写入共享缓存）
        Long uid = UserHolder.userId();
        if (favoriteMapper != null && uid != null) {
            Long cnt = favoriteMapper.selectCount(new LambdaQueryWrapper<PetFavorite>()
                    .eq(PetFavorite::getUserId, uid).eq(PetFavorite::getPetId, pet.getId()));
            pet.setFavorited(cnt != null && cnt > 0);
        } else {
            pet.setFavorited(false);
        }
        if (shelterService != null) {
            shelterService.recordPageView(pet.getShelterId());
        }
        return pet;
    }

    /** 后台更新档案：先更新数据库（带 shelter_id 隔离条件），再主动删除缓存。不允许经此接口直接修改 status。 */
    public void update(Pet patch) {
        // 发布人、来源与状态不允许通过后台编辑接口随意改写
        patch.setOwnerUserId(null);
        patch.setSource(null);
        patch.setStatus(null);
        int n = petMapper.updateById(patch);
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        cacheClient.delete(CACHE_PREFIX + patch.getId());
    }

    /** 上架(0)/下架(3)：严格校验状态机，仅允许 0 <-> 3 流转，禁止篡改审核中(1)/已领养(2)宠物。 */
    public void changeStatus(Long id, int status) {
        if (status != STATUS_WAITING && status != STATUS_OFFLINE) {
            throw new BizException(ErrorCode.BAD_REQUEST, "仅支持上架(0)或下架(3)操作");
        }
        Pet current = petMapper.selectById(id);
        if (current == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "宠物不存在");
        }
        int curStatus = current.getStatus() == null ? STATUS_WAITING : current.getStatus();
        if (curStatus == STATUS_REVIEWING || curStatus == STATUS_ADOPTED) {
            throw new BizException(ErrorCode.CONFLICT, "审核中或已领养的宠物不可直接上下架，请先处理对应领养申请");
        }
        if (curStatus == status) {
            cacheClient.delete(CACHE_PREFIX + id);
            return;
        }
        int n = petMapper.update(null, new LambdaUpdateWrapper<Pet>()
                .eq(Pet::getId, id)
                .eq(Pet::getStatus, curStatus)
                .set(Pet::getStatus, status));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "宠物状态已变更，请刷新后重试");
        }
        cacheClient.delete(CACHE_PREFIX + id);
    }

    /** 多维筛选分页（C 端）：默认不展示已下架，且禁止通过 status=3 读取已下架。 */
    public PageResult<Pet> page(PetQuery q) {
        LambdaQueryWrapper<Pet> w = baseQuery(q);
        if (q.getStatus() != null && q.getStatus() >= 0 && q.getStatus() < STATUS_OFFLINE) {
            w.eq(Pet::getStatus, q.getStatus());
        } else {
            w.ne(Pet::getStatus, STATUS_OFFLINE);
        }
        if (StringUtils.hasText(q.getCity()) && shelterMapper != null) {
            String targetCity = CityUtils.normalize(q.getCity());
            List<Long> shelterIds = shelterMapper.selectList(null).stream()
                    .filter(s -> targetCity.equals(CityUtils.cityOfAddress(s.getAddress())))
                    .map(Shelter::getId)
                    .collect(Collectors.toList());
            if (shelterIds.isEmpty()) {
                return new PageResult<>(0, new ArrayList<>());
            }
            w.in(Pet::getShelterId, shelterIds);
        }
        Page<Pet> pg = petMapper.selectPage(new Page<>(q.getPage(), q.getPageSize()), w);
        enrichShelters(pg.getRecords());
        return PageResult.of(pg);
    }

    /** 后台分页：默认展示全部状态（含已下架），并支持按状态筛选；租户隔离由拦截器追加。 */
    public PageResult<Pet> adminPage(PetQuery q) {
        LambdaQueryWrapper<Pet> w = baseQuery(q);
        w.eq(q.getStatus() != null, Pet::getStatus, q.getStatus());
        Page<Pet> pg = petMapper.selectPage(new Page<>(q.getPage(), q.getPageSize()), w);
        enrichShelters(pg.getRecords());
        return PageResult.of(pg);
    }

    private void enrichShelters(List<Pet> pets) {
        if (shelterMapper == null || pets == null || pets.isEmpty()) {
            return;
        }
        Set<Long> sids = pets.stream().map(Pet::getShelterId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (sids.isEmpty()) {
            return;
        }
        Map<Long, Shelter> map = shelterMapper.selectBatchIds(sids).stream()
                .collect(Collectors.toMap(Shelter::getId, x -> x));
        for (Pet p : pets) {
            Shelter s = map.get(p.getShelterId());
            if (s != null) {
                p.setShelterName(s.getName());
                p.setShelterAddress(s.getAddress());
                p.setShelterCity(CityUtils.cityOfAddress(s.getAddress()));
                p.setShelterCertStatus(s.getCertStatus());
            }
        }
    }

    private LambdaQueryWrapper<Pet> baseQuery(PetQuery q) {
        LambdaQueryWrapper<Pet> w = new LambdaQueryWrapper<Pet>()
                .eq(StringUtils.hasText(q.getSpecies()), Pet::getSpecies, q.getSpecies())
                .eq(q.getGender() != null, Pet::getGender, q.getGender())
                .eq(StringUtils.hasText(q.getSize()), Pet::getSize, q.getSize())
                .eq(q.getNeutered() != null, Pet::getNeutered, q.getNeutered())
                .eq(q.getVaccinated() != null, Pet::getVaccinated, q.getVaccinated())
                .ge(q.getAgeMin() != null, Pet::getAgeMonth, q.getAgeMin())
                .le(q.getAgeMax() != null, Pet::getAgeMonth, q.getAgeMax())
                .orderByDesc(Pet::getCreateTime).orderByDesc(Pet::getId);
        if (StringUtils.hasText(q.getKeyword())) {
            String kw = q.getKeyword().trim()
                    .replace("\\", "\\\\")
                    .replace("%", "\\%")
                    .replace("_", "\\_");
            w.and(x -> x.like(Pet::getName, kw)
                    .or().like(Pet::getBreed, kw)
                    .or().like(Pet::getSpecies, kw)
                    .or().like(Pet::getPersonality, kw));
        }
        return w;
    }

    /** 后台新增宠物档案，归属当前救助站，初始状态强制为待领养(0)。 */
    public Pet create(Pet pet, Long shelterId) {
        pet.setId(null);
        pet.setShelterId(shelterId);
        pet.setSource(0);
        pet.setOwnerUserId(null);
        pet.setStatus(STATUS_WAITING);
        petMapper.insert(pet);
        return pet;
    }
}
