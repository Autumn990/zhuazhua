package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.dto.AdoptForm;
import com.zhuazhua.module.pet.dto.AdoptionVO;
import com.zhuazhua.module.pet.service.AdoptionService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@Tag(name = "领养申请")
@RestController
@RequestMapping("/api/adoptions")
public class AdoptionController {
    @Resource
    private AdoptionService adoptionService;

    @Operation(summary = "提交领养申请")
    @PostMapping
    public Result<Map<String, Long>> submit(@Validated @RequestBody AdoptForm form) {
        return Result.ok(Map.of("id", adoptionService.submit(UserHolder.userId(), form)));
    }

    @Operation(summary = "我的领养申请列表")
    @GetMapping("/mine")
    public Result<List<AdoptionVO>> mine() {
        return Result.ok(adoptionService.mine(UserHolder.userId()));
    }

    @Operation(summary = "申请详情与进度时间线")
    @GetMapping("/{id}")
    public Result<AdoptionVO> detail(@PathVariable Long id) {
        return Result.ok(adoptionService.detailForUser(id, UserHolder.userId()));
    }

    @Operation(summary = "用户主动撤回待审核领养申请")
    @PostMapping("/{id}/cancel")
    public Result<Void> cancel(@PathVariable Long id) {
        adoptionService.cancel(id, UserHolder.userId());
        return Result.ok();
    }
}