package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.dto.AdoptionVO;
import com.zhuazhua.module.pet.service.AdoptionService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Map;

@Tag(name = "后台-领养审核")
@RestController
@RequestMapping("/admin/adoptions")
public class AdminAdoptionController {
    @Resource
    private AdoptionService adoptionService;

    @Operation(summary = "申请列表（A04）：status 0待审核/1通过/2驳回")
    @GetMapping
    public Result<PageResult<AdoptionVO>> page(@RequestParam(required = false) Integer status,
                                               @RequestParam(required = false) String keyword,
                                               @RequestParam(defaultValue = "1") int page,
                                               @RequestParam(defaultValue = "10") int size) {
        return Result.ok(adoptionService.adminPage(status, keyword, page, size));
    }

    @Operation(summary = "申请详情（A05）")
    @GetMapping("/{id}")
    public Result<AdoptionVO> detail(@PathVariable Long id) {
        return Result.ok(adoptionService.adminDetail(id));
    }

    @Operation(summary = "审核通过：宠物 -> 已领养")
    @PostMapping("/{id}/approve")
    public Result<Void> approve(@PathVariable Long id) {
        adoptionService.approve(id, UserHolder.userId());
        return Result.ok();
    }

    @Operation(summary = "驳回：宠物 -> 待领养")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @RequestBody Map<String, String> body) {
        adoptionService.reject(id, UserHolder.userId(), body.get("reason"));
        return Result.ok();
    }
}