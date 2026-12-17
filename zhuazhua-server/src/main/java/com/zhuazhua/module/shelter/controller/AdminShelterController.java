package com.zhuazhua.module.shelter.controller;

import com.zhuazhua.common.Result;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.service.ShelterService;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@Tag(name = "后台-工作台/统计/设置")
@RestController
@RequestMapping("/admin")
public class AdminShelterController {
    @Resource
    private ShelterService service;

    @Operation(summary = "工作台 KPI（A01）")
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(service.dashboard());
    }

    @Operation(summary = "近 N 日趋势（A12，默认 30）")
    @GetMapping("/stats/trend")
    public Result<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "30") int days) {
        return Result.ok(service.trend(days));
    }

    @Operation(summary = "类别分布（A12）")
    @GetMapping("/stats/category")
    public Result<Map<String, Object>> category() {
        return Result.ok(service.category());
    }

    @Operation(summary = "用户管理（A11）：与本站有申请/订单往来的用户")
    @GetMapping("/users")
    public Result<List<User>> users(@RequestParam(required = false) String keyword) {
        return Result.ok(service.relatedUsers(keyword));
    }

    @Operation(summary = "救助站资料（A13）")
    @GetMapping("/shelter")
    public Result<Shelter> profile() {
        return Result.ok(service.profile(UserHolder.requireShelterId()));
    }

    @Operation(summary = "更新救助站资料")
    @PutMapping("/shelter")
    public Result<Shelter> update(@RequestBody Shelter s) {
        return Result.ok(service.updateProfile(UserHolder.requireShelterId(), s));
    }

    @Operation(summary = "提交认证材料")
    @PostMapping("/shelter/cert")
    public Result<Void> cert(@RequestBody Map<String, String> body) {
        service.submitCert(UserHolder.requireShelterId(), body.get("certImage"));
        return Result.ok();
    }
}