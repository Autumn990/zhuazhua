package com.zhuazhua.module.mall.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.dto.ActivityForm;
import com.zhuazhua.module.mall.dto.ActivityVO;
import com.zhuazhua.module.mall.dto.OrderVO;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.service.MallService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@Tag(name = "后台-商品/活动/订单")
@RestController
@RequestMapping("/admin")
public class AdminMallController {
    @Resource
    private MallService mallService;

    @Operation(summary = "商品列表（A07）")
    @GetMapping("/products")
    public Result<PageResult<MallProduct>> products(@RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) Integer status,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size) {
        return Result.ok(mallService.products(category, keyword, status, page, size));
    }

    @Operation(summary = "新增商品")
    @PostMapping("/products")
    public Result<MallProduct> createProduct(@RequestBody MallProduct p) {
        return Result.ok(mallService.createProduct(p, UserHolder.requireShelterId()));
    }

    @Operation(summary = "编辑商品/上下架(status)")
    @PutMapping("/products/{id}")
    public Result<Void> updateProduct(@PathVariable Long id, @RequestBody MallProduct p) {
        p.setId(id);
        mallService.updateProduct(p);
        return Result.ok();
    }

    @Operation(summary = "活动列表（A08）")
    @GetMapping("/activities")
    public Result<List<ActivityVO>> activities() {
        return Result.ok(mallService.activities(false));
    }

    @Operation(summary = "活动详情")
    @GetMapping("/activities/{id}")
    public Result<ActivityVO> activity(@PathVariable Long id) {
        return Result.ok(mallService.activity(id, false));
    }

    @Operation(summary = "创建活动")
    @PostMapping("/activities")
    public Result<Map<String, Long>> createActivity(@Validated @RequestBody ActivityForm f) {
        return Result.ok(Map.of("id", mallService.createActivity(f, UserHolder.requireShelterId())));
    }

    @Operation(summary = "编辑活动（预热后不可编辑）")
    @PutMapping("/activities/{id}")
    public Result<Void> updateActivity(@PathVariable Long id, @Validated @RequestBody ActivityForm f) {
        mallService.updateActivity(id, f);
        return Result.ok();
    }

    @Operation(summary = "发布(1)/关闭(2)活动")
    @PostMapping("/activities/{id}/status")
    public Result<Void> activityStatus(@PathVariable Long id, @RequestParam int status) {
        mallService.changeActivityStatus(id, status);
        return Result.ok();
    }

    @Operation(summary = "订单列表（A09）status: 1待发货 2已发货 3已完成")
    @GetMapping("/orders")
    public Result<PageResult<OrderVO>> orders(@RequestParam(required = false) Integer status,
                                              @RequestParam(required = false) String keyword,
                                              @RequestParam(defaultValue = "1") int page,
                                              @RequestParam(defaultValue = "10") int size) {
        return Result.ok(mallService.adminOrders(status, keyword, page, size));
    }

    @Operation(summary = "订单详情")
    @GetMapping("/orders/{id}")
    public Result<OrderVO> order(@PathVariable Long id) {
        return Result.ok(mallService.adminOrder(id));
    }

    @Operation(summary = "发货并填写物流单号")
    @PostMapping("/orders/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, @RequestBody Map<String, String> body) {
        mallService.ship(id, body.get("company"), body.get("logisticsNo"));
        return Result.ok();
    }
}