package com.zhuazhua.module.mall.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.mall.entity.FlashActivity;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.mapper.FlashActivityMapper;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.mall.service.FlashService;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.Map;

@Tag(name = "后台-抢购活动")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin/activities")
public class AdminActivityController {
    @Resource
    private FlashService flashService;
    @Resource
    private FlashActivityMapper activityMapper;
    @Resource
    private MallOrderMapper orderMapper;
    @Resource
    private StringRedisTemplate redis;

    @Operation(summary = "库存预热到 Redis（仅本救助站活动）")
    @PostMapping("/{id}/warmup")
    public Result<Void> warmup(@PathVariable Long id) {
        flashService.warmup(id);
        return Result.ok();
    }

    @Operation(summary = "活动库存实时监控（对比 Redis 缓存与 DB 库存/订单数）")
    @GetMapping("/{id}/monitor")
    public Result<Map<String, Object>> monitor(@PathVariable Long id) {
        FlashActivity a = activityMapper.selectById(id);
        if (a == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "活动不存在");
        }
        String rStock = redis.opsForValue().get(FlashService.stockKey(id));
        Long rUsers = redis.opsForSet().size(FlashService.usersKey(id));
        Long dbOrders = orderMapper.selectCount(new LambdaQueryWrapper<MallOrder>().eq(MallOrder::getActivityId, id));
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("activityId", id);
        m.put("totalStock", a.getTotalStock());
        m.put("dbStock", a.getStock());
        m.put("redisStock", rStock == null ? null : Integer.parseInt(rStock));
        m.put("redisBoughtUsers", rUsers == null ? 0 : rUsers);
        m.put("dbOrders", dbOrders);
        m.put("warmedUp", a.getWarmedUp());
        return Result.ok(m);
    }
}