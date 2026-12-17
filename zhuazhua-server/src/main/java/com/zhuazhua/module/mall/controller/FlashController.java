package com.zhuazhua.module.mall.controller;

import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.dto.GrabForm;
import com.zhuazhua.module.mall.dto.GrabVO;
import com.zhuazhua.module.mall.dto.OrderStatusVO;
import com.zhuazhua.module.mall.service.FlashService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.validation.Valid;

@Tag(name = "公益抢购")
@RestController
@RequestMapping("/api")
public class FlashController {
    @Resource
    private FlashService flashService;

    @Operation(summary = "抢购：Lua 原子校验，立即返回订单号，订单异步创建")
    @PostMapping("/mall/flash/{activityId}/grab")
    public Result<GrabVO> grab(@PathVariable Long activityId, @Valid @RequestBody GrabForm form) {
        return Result.ok(flashService.grab(activityId, UserHolder.userId(), form));
    }

    @Operation(summary = "订单状态轮询")
    @GetMapping("/orders/{orderNo}/status")
    public Result<OrderStatusVO> status(@PathVariable Long orderNo) {
        return Result.ok(flashService.status(orderNo, UserHolder.userId()));
    }
}