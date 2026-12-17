package com.zhuazhua.module.mall.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.dto.SupplyOrderVO;
import com.zhuazhua.module.mall.service.SupplyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Map;

@Tag(name = "后台-宠物用品订单")
@RestController
@RequestMapping("/admin/supply-orders")
public class AdminSupplyController {
    @Resource
    private SupplyService supplyService;

    @Operation(summary = "宠物用品订单列表（仅本救助站）status: 1待发货 2已发货 3已完成")
    @GetMapping
    public Result<PageResult<SupplyOrderVO>> list(@RequestParam(required = false) Integer status,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(supplyService.adminOrders(status, page, size));
    }

    @Operation(summary = "宠物用品订单详情")
    @GetMapping("/{id}")
    public Result<SupplyOrderVO> detail(@PathVariable Long id) {
        return Result.ok(supplyService.adminOrder(id));
    }

    @Operation(summary = "宠物用品订单发货")
    @PostMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, @RequestBody Map<String, String> body) {
        supplyService.ship(id, body.get("company"), body.get("logisticsNo"));
        return Result.ok();
    }
}
