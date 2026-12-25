package com.zhuazhua.module.pet.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.entity.PetFavorite;
import com.zhuazhua.module.pet.mapper.PetFavoriteMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "宠物收藏")
@RestController
@RequestMapping("/api/pets")
public class PetFavoriteController {
    @Resource
    private PetFavoriteMapper favMapper;
    @Resource
    private PetMapper petMapper;

    @Operation(summary = "收藏 / 取消收藏宠物（切换）")
    @PostMapping("/{id}/favorite")
    public Result<Map<String, Object>> toggle(@PathVariable Long id) {
        Pet pet = petMapper.selectById(id);
        if (pet == null || (pet.getStatus() != null && pet.getStatus() == PetService.STATUS_OFFLINE)) {
            throw new BizException(ErrorCode.NOT_FOUND, "宠物不存在或已下架");
        }
        Long uid = UserHolder.userId();
        int removed = favMapper.delete(new LambdaQueryWrapper<PetFavorite>()
                .eq(PetFavorite::getUserId, uid).eq(PetFavorite::getPetId, id));
        boolean favorited;
        if (removed > 0) {
            favorited = false;
        } else {
            PetFavorite f = new PetFavorite();
            f.setUserId(uid);
            f.setPetId(id);
            try {
                favMapper.insert(f);
            } catch (DuplicateKeyException ignore) {
            }
            favorited = true;
        }
        return Result.ok(Map.of("favorited", favorited));
    }

    @Operation(summary = "我的收藏宠物列表（过滤已下架并保持收藏时间倒序）")
    @GetMapping("/favorites")
    public Result<List<Pet>> list() {
        List<Long> ids = favMapper.selectList(new LambdaQueryWrapper<PetFavorite>()
                        .eq(PetFavorite::getUserId, UserHolder.userId())
                        .orderByDesc(PetFavorite::getId)
                        .last("LIMIT 100"))
                .stream().map(PetFavorite::getPetId).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return Result.ok(new ArrayList<>());
        }
        Map<Long, Pet> map = petMapper.selectBatchIds(ids).stream()
                .filter(p -> p.getStatus() == null || p.getStatus() != PetService.STATUS_OFFLINE)
                .collect(Collectors.toMap(Pet::getId, x -> x));
        List<Pet> ordered = new ArrayList<>();
        for (Long id : ids) {
            Pet p = map.get(id);
            if (p != null) {
                ordered.add(p);
            }
        }
        return Result.ok(ordered);
    }
}
