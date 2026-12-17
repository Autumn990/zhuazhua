package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.PetMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.security.UserHolder;
import javax.annotation.Resource;
import java.util.List;

/** 阶段 2 仅提供只读接口，用于验证救助站隔离；完整 CRUD 在阶段 4 补全。 */
@Tag(name = "后台-宠物")
@RestController
@RequestMapping("/admin/pets")
public class AdminPetController {
    @Resource
    private PetMapper petMapper;
    @Resource
    private PetService petService;

    @Operation(summary = "本救助站宠物列表（自动按会话 shelterId 隔离）")
    @GetMapping
    public Result<List<Pet>> list() {
        return Result.ok(petMapper.selectList(null));
    }

    @Operation(summary = "宠物详情，非本站宠物返回 404")
    @GetMapping("/{id}")
    public Result<Pet> get(@PathVariable Long id) {
        Pet p = petMapper.selectById(id);
        if (p == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return Result.ok(p);
    }

    @Operation(summary = "更新宠物档案（先写库后删缓存）")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Pet pet) {
        if (pet.getAgeMonth() != null && pet.getAgeMonth() < 0) {
            throw new BizException("宠物月龄不能为负数");
        }
        pet.setId(id);
        pet.setShelterId(null);
        pet.setCreateTime(null);
        pet.setUpdateTime(null);
        petService.update(pet);
        return Result.ok();
    }

    @Operation(summary = "上架(0)/下架(3)")
    @PostMapping("/{id}/status")
    public Result<Void> status(@PathVariable Long id, @RequestParam int status) {
        petService.changeStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "新增宠物档案（归属当前救助站）")
    @PostMapping
    public Result<Pet> create(@RequestBody Pet pet) {
        if (pet.getName() == null || pet.getName().trim().isEmpty()) {
            throw new BizException("宠物昵称不能为空");
        }
        if (pet.getAgeMonth() != null && pet.getAgeMonth() < 0) {
            throw new BizException("宠物月龄不能为负数");
        }
        return Result.ok(petService.create(pet, UserHolder.requireShelterId()));
    }

    @Operation(summary = "分页筛选宠物（A02）")
    @GetMapping("/page")
    public Result<com.zhuazhua.common.PageResult<Pet>> page(com.zhuazhua.module.pet.dto.PetQuery q) {
        return Result.ok(petService.adminPage(q));
    }
}