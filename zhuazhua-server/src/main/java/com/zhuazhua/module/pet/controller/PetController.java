package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.entity.AdoptionNotice;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.service.NoticeService;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.security.Anonymous;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.pet.dto.PetQuery;
import javax.annotation.Resource;

@Anonymous
@Tag(name = "宠物领养(公开)")
@RestController
@RequestMapping("/api")
public class PetController {
    @Resource
    private PetService petService;
    @Resource
    private NoticeService noticeService;

    @Operation(summary = "宠物详情（缓存）")
    @GetMapping("/pets/{id}")
    public Result<Pet> detail(@PathVariable Long id) {
        return Result.ok(petService.getDetail(id));
    }

    @Operation(summary = "救助站当前领养须知（缓存）")
    @GetMapping("/shelters/{shelterId}/notice")
    public Result<AdoptionNotice> notice(@PathVariable Long shelterId) {
        return Result.ok(noticeService.getPublished(shelterId));
    }

    @Operation(summary = "宠物列表：物种/性别/体型/年龄(月)/绝育/免疫/关键词多维筛选")
    @GetMapping("/pets")
    public Result<PageResult<Pet>> list(PetQuery q) {
        return Result.ok(petService.page(q));
    }
}