package com.zhuazhua.module.mall.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.dto.SupplyOrderVO;
import com.zhuazhua.module.mall.service.SupplyService;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.Map;

@Tag(name = "后台-宠物用品订单")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin/supply-orders")
public class AdminSupplyController {
    @Resource
    private SupplyService supplyService;

    @Operation(summary = "宠物用品订单列表（仅本救助站）status: 0待支付 1待发货 2已发货 3已完成 4已取消")
    @GetMapping
    public Result<PageResult<SupplyOrderVO>> list(@RequestParam(required = false) Integer status,
                                                  @RequestParam(required = false) String keyword,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "10") int size) {
        return Result.ok(supplyService.adminOrders(status, keyword, page, size));
    }

    @Operation(summary = "宠物用品订单详情")
    @GetMapping("/{id}")
    public Result<SupplyOrderVO> detail(@PathVariable Long id) {
        return Result.ok(supplyService.adminOrder(id));
    }

    @Operation(summary = "按需查看用品订单收货人明文联系方式（记录审计日志）")
    @GetMapping("/{id}/contact")
    public Result<Map<String, String>> contact(@PathVariable Long id) {
        return Result.ok(supplyService.adminContact(id));
    }

    @Operation(summary = "宠物用品订单发货")
    @PostMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        supplyService.ship(id, body == null ? null : body.get("company"), body == null ? null : body.get("logisticsNo"));
        return Result.ok();
    }
}
