package com.zhuazhua.module.mall.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.dto.ActivityVO;
import com.zhuazhua.module.mall.dto.OrderVO;
import com.zhuazhua.module.mall.entity.MallProduct;
import com.zhuazhua.module.mall.service.MallService;
import com.zhuazhua.security.Anonymous;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

@Tag(name = "公益商城")
@RestController
@RequestMapping("/api")
public class MallController {
    @Resource
    private MallService mallService;

    @Anonymous
    @Operation(summary = "公益商品列表（仅上架）")
    @GetMapping("/mall/products")
    public Result<PageResult<MallProduct>> products(@RequestParam(required = false) String category,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "12") int size) {
        return Result.ok(mallService.products(category, keyword, 1, page, size));
    }

    @Anonymous
    @Operation(summary = "商品详情")
    @GetMapping("/mall/products/{id}")
    public Result<MallProduct> product(@PathVariable Long id) {
        return Result.ok(mallService.product(id));
    }

    @Anonymous
    @Operation(summary = "抢购活动列表，可选 city 仅返回该城市活动（进行中优先）")
    @GetMapping("/mall/activities")
    public Result<List<ActivityVO>> activities(@RequestParam(required = false) String city) {
        return Result.ok(mallService.activities(true, city));
    }

    @Anonymous
    @Operation(summary = "抢购活动详情")
    @GetMapping("/mall/activities/{id}")
    public Result<ActivityVO> activity(@PathVariable Long id) {
        return Result.ok(mallService.activity(id, true));
    }

    @Operation(summary = "我的公益订单，status: 1待发货 2已发货 3已完成 5待支付 6已取消")
    @GetMapping("/orders/mine")
    public Result<PageResult<OrderVO>> mine(@RequestParam(required = false) Integer status,
                                            @RequestParam(defaultValue = "1") int page,
                                            @RequestParam(defaultValue = "10") int size) {
        return Result.ok(mallService.myOrders(UserHolder.userId(), status, page, size));
    }

    @Operation(summary = "C 端订单详情（仅本人可见）")
    @GetMapping("/orders/{orderNo}")
    public Result<OrderVO> orderDetail(@PathVariable Long orderNo) {
        return Result.ok(mallService.myOrderDetail(UserHolder.userId(), orderNo));
    }

    @Operation(summary = "支付待支付公益订单（需开启支付开关/接入真实回调）")
    @PostMapping("/orders/{orderNo}/pay")
    public Result<Void> pay(@PathVariable Long orderNo) {
        mallService.payOrder(UserHolder.userId(), orderNo);
        return Result.ok();
    }

    @Operation(summary = "取消待支付/待发货公益订单并回补库存")
    @PostMapping("/orders/{orderNo}/cancel")
    public Result<Void> cancel(@PathVariable Long orderNo) {
        mallService.cancelOrder(UserHolder.userId(), orderNo);
        return Result.ok();
    }

    @Operation(summary = "确认收货")
    @PostMapping("/orders/{orderNo}/confirm")
    public Result<Void> confirm(@PathVariable Long orderNo) {
        mallService.confirmReceipt(UserHolder.userId(), orderNo);
        return Result.ok();
    }
}
