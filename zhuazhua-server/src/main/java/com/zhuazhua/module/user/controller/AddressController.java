package com.zhuazhua.module.user.controller;

import com.zhuazhua.common.Result;
import com.zhuazhua.module.user.dto.UserAddressForm;
import com.zhuazhua.module.user.entity.UserAddress;
import com.zhuazhua.module.user.service.UserAddressService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

@Tag(name = "个人中心：收货地址簿")
@RestController
@RequestMapping("/api/addresses")
public class AddressController {
    @Resource
    private UserAddressService addressService;

    @Operation(summary = "查询当前用户的收货地址列表（默认地址优先）")
    @GetMapping
    public Result<List<UserAddress>> list() {
        return Result.ok(addressService.list(UserHolder.userId()));
    }

    @Operation(summary = "新增收货地址")
    @PostMapping
    public Result<UserAddress> create(@Validated @RequestBody UserAddressForm form) {
        return Result.ok(addressService.create(UserHolder.userId(), form));
    }

    @Operation(summary = "修改收货地址")
    @PutMapping("/{id}")
    public Result<UserAddress> update(@PathVariable Long id, @Validated @RequestBody UserAddressForm form) {
        return Result.ok(addressService.update(UserHolder.userId(), id, form));
    }

    @Operation(summary = "设为默认收货地址")
    @PostMapping("/{id}/default")
    public Result<Void> setDefault(@PathVariable Long id) {
        addressService.setDefault(UserHolder.userId(), id);
        return Result.ok();
    }

    @Operation(summary = "删除收货地址")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        addressService.delete(UserHolder.userId(), id);
        return Result.ok();
    }
}
