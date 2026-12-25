package com.zhuazhua.module.mall.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.dto.SupplyOrderForm;
import com.zhuazhua.module.mall.dto.SupplyOrderVO;
import com.zhuazhua.module.mall.dto.SupplyProductVO;
import com.zhuazhua.module.mall.service.SupplyService;
import com.zhuazhua.security.Anonymous;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

@Tag(name = "宠物用品售卖")
@RestController
@RequestMapping("/api/mall/supplies")
public class SupplyController {
    @Resource
    private SupplyService supplyService;

    @Anonymous
    @Operation(summary = "宠物用品在售动态分类列表")
    @GetMapping("/categories")
    public Result<List<String>> categories() {
        return Result.ok(supplyService.categories());
    }

    @Anonymous
    @Operation(summary = "宠物用品在售列表：分类/关键词/城市筛选，按销量倒序")
    @GetMapping
    public Result<PageResult<SupplyProductVO>> list(@RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String city,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "12") int size) {
        return Result.ok(supplyService.page(category, keyword, city, page, size));
    }

    @Operation(summary = "我的宠物用品订单列表")
    @GetMapping("/orders/mine")
    public Result<PageResult<SupplyOrderVO>> myOrders(@RequestParam(required = false) Integer status,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return Result.ok(supplyService.myOrders(UserHolder.userId(), status, page, size));
    }

    @Operation(summary = "我的宠物用品订单详情")
    @GetMapping("/orders/{orderNo}")
    public Result<SupplyOrderVO> myOrder(@PathVariable Long orderNo) {
        return Result.ok(supplyService.myOrder(UserHolder.userId(), orderNo));
    }

    @Operation(summary = "支付待支付用品订单")
    @PostMapping("/orders/{orderNo}/pay")
    public Result<Void> pay(@PathVariable Long orderNo) {
        supplyService.pay(UserHolder.userId(), orderNo);
        return Result.ok();
    }

    @Operation(summary = "取消待支付/待发货用品订单并回补库存")
    @PostMapping("/orders/{orderNo}/cancel")
    public Result<Void> cancel(@PathVariable Long orderNo) {
        supplyService.cancel(UserHolder.userId(), orderNo);
        return Result.ok();
    }

    @Operation(summary = "确认收货（仅已发货订单）")
    @PostMapping("/orders/{orderNo}/confirm")
    public Result<Void> confirm(@PathVariable Long orderNo) {
        supplyService.confirm(UserHolder.userId(), orderNo);
        return Result.ok();
    }

    @Anonymous
    @Operation(summary = "宠物用品详情（含库存/销量/所属救助站）")
    @GetMapping("/{id}")
    public Result<SupplyProductVO> detail(@PathVariable Long id) {
        return Result.ok(supplyService.detail(id));
    }

    @Operation(summary = "购买宠物用品下单：正价生成待支付订单，0元直接待发货")
    @PostMapping("/{id}/orders")
    public Result<SupplyOrderVO> buy(@PathVariable Long id, @Validated @RequestBody SupplyOrderForm form) {
        return Result.ok(supplyService.buy(id, UserHolder.userId(), form));
    }
}
