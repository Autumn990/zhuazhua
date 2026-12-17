package com.zhuazhua.module.pet.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.cache.CacheClient;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.pet.dto.PetQuery;
import org.springframework.util.StringUtils;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.concurrent.TimeUnit;

@Service
public class PetService {
    public static final String CACHE_PREFIX = "cache:pet:";
    /** 宠物状态：已下架 */
    public static final int STATUS_OFFLINE = 3;

    @Resource
    private CacheClient cacheClient;
    @Resource
    private PetMapper petMapper;
    @Resource
    private UserMapper userMapper;

    /** C 端宠物详情：Redis 缓存 + 空值防穿透 + 互斥锁防击穿。 */
    public Pet getDetail(Long id) {
        Pet pet = cacheClient.queryWithMutex(CACHE_PREFIX, id, Pet.class, petMapper::selectById, 30, TimeUnit.MINUTES);
        if (pet == null || pet.getStatus() != null && pet.getStatus() == STATUS_OFFLINE) {
            throw new BizException(ErrorCode.NOT_FOUND, "宠物不存在或已下架");
        }
        // 个人送养：补充发布人昵称/头像（不写入缓存，读取时实时补全）
        if (pet.getSource() != null && pet.getSource() == 1 && pet.getOwnerUserId() != null) {
            User owner = userMapper.selectById(pet.getOwnerUserId());
            if (owner != null) {
                pet.setPublisherName(owner.getNickname());
                pet.setPublisherAvatar(owner.getAvatar());
            }
        }
        return pet;
    }

    /** 后台更新档案：先更新数据库（带 shelter_id 隔离条件），再主动删除缓存。 */
    public void update(Pet patch) {
        // 发布人与来源不允许通过后台编辑接口修改
        patch.setOwnerUserId(null);
        patch.setSource(null);
        int n = petMapper.updateById(patch);
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        cacheClient.delete(CACHE_PREFIX + patch.getId());
    }

    /** 上架/下架：同样先写库再删缓存。 */
    public void changeStatus(Long id, int status) {
        Pet p = new Pet();
        p.setId(id);
        p.setStatus(status);
        update(p);
    }

    /** 多维筛选分页（C 端）：默认不展示已下架，且禁止通过 status=3 读取已下架。 */
    public PageResult<Pet> page(PetQuery q) {
        LambdaQueryWrapper<Pet> w = baseQuery(q);
        if (q.getStatus() != null && q.getStatus() >= 0 && q.getStatus() < STATUS_OFFLINE) {
            w.eq(Pet::getStatus, q.getStatus());
        } else {
            w.ne(Pet::getStatus, STATUS_OFFLINE);
        }
        return PageResult.of(petMapper.selectPage(new Page<>(q.getPage(), q.getPageSize()), w));
    }

    /** 后台分页：默认展示全部状态（含已下架），并支持按状态筛选；租户隔离由拦截器追加。 */
    public PageResult<Pet> adminPage(PetQuery q) {
        LambdaQueryWrapper<Pet> w = baseQuery(q);
        w.eq(q.getStatus() != null, Pet::getStatus, q.getStatus());
        return PageResult.of(petMapper.selectPage(new Page<>(q.getPage(), q.getPageSize()), w));
    }

    private LambdaQueryWrapper<Pet> baseQuery(PetQuery q) {
        return new LambdaQueryWrapper<Pet>()
                .eq(StringUtils.hasText(q.getSpecies()), Pet::getSpecies, q.getSpecies())
                .eq(q.getGender() != null, Pet::getGender, q.getGender())
                .eq(StringUtils.hasText(q.getSize()), Pet::getSize, q.getSize())
                .eq(q.getNeutered() != null, Pet::getNeutered, q.getNeutered())
                .eq(q.getVaccinated() != null, Pet::getVaccinated, q.getVaccinated())
                .ge(q.getAgeMin() != null, Pet::getAgeMonth, q.getAgeMin())
                .le(q.getAgeMax() != null, Pet::getAgeMonth, q.getAgeMax())
                .like(StringUtils.hasText(q.getKeyword()), Pet::getName, q.getKeyword())
                .orderByDesc(Pet::getCreateTime).orderByDesc(Pet::getId);
    }

    /** 后台新增宠物档案，归属当前救助站。 */
    public Pet create(Pet pet, Long shelterId) {
        pet.setId(null);
        pet.setShelterId(shelterId);
        pet.setSource(0);
        pet.setOwnerUserId(null);
        if (pet.getStatus() == null) {
            pet.setStatus(0);
        }
        petMapper.insert(pet);
        return pet;
    }
}