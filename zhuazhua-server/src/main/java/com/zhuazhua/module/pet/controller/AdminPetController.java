package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.dto.PetQuery;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.PetMapper;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Set;

@Tag(name = "后台-宠物")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin/pets")
public class AdminPetController {
    private static final Set<String> VALID_SPECIES = Set.of("猫", "狗", "其他");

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

    @Operation(summary = "更新宠物档案（先写库后删缓存；不可直接改写状态）")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody Pet pet) {
        validatePetFields(pet, false);
        pet.setId(id);
        pet.setShelterId(null);
        pet.setStatus(null);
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
        validatePetFields(pet, true);
        return Result.ok(petService.create(pet, UserHolder.requireShelterId()));
    }

    @Operation(summary = "分页筛选宠物（A02）")
    @GetMapping("/page")
    public Result<PageResult<Pet>> page(PetQuery q) {
        return Result.ok(petService.adminPage(q));
    }

    private void validatePetFields(Pet pet, boolean creating) {
        if (pet == null) {
            throw new BizException("请填写宠物信息");
        }
        if (creating && (pet.getName() == null || pet.getName().trim().isEmpty())) {
            throw new BizException("宠物昵称不能为空");
        }
        if (pet.getName() != null) {
            String n = pet.getName().trim();
            if (n.isEmpty() || n.length() > 32) {
                throw new BizException("宠物昵称需为 1-32 字");
            }
            pet.setName(n);
        }
        if (creating && (pet.getSpecies() == null || !VALID_SPECIES.contains(pet.getSpecies().trim()))) {
            throw new BizException("物种仅支持 猫/狗/其他");
        }
        if (pet.getSpecies() != null && !VALID_SPECIES.contains(pet.getSpecies().trim())) {
            throw new BizException("物种仅支持 猫/狗/其他");
        }
        if (pet.getBreed() != null && pet.getBreed().length() > 32) {
            throw new BizException("品种最多 32 字");
        }
        if (pet.getAgeMonth() != null && (pet.getAgeMonth() < 0 || pet.getAgeMonth() > 360)) {
            throw new BizException("宠物月龄需在 0-360 之间");
        }
        if (pet.getHealth() != null && pet.getHealth().length() > 200) {
            throw new BizException("健康描述最多 200 字");
        }
        if (pet.getPersonality() != null && pet.getPersonality().length() > 200) {
            throw new BizException("性格特点最多 200 字");
        }
        if (pet.getStory() != null && pet.getStory().length() > 2000) {
            throw new BizException("救助故事最多 2000 字");
        }
        if (pet.getCover() != null && pet.getCover().length() > 255) {
            throw new BizException("封面图地址最多 255 字符");
        }
    }
}
