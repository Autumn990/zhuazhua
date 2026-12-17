package com.zhuazhua.module.user.controller;

import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

@Tag(name = "用户")
@RestController
@RequestMapping("/api/user")
public class UserController {
    @Resource
    private UserMapper userMapper;

    @Operation(summary = "当前登录用户信息")
    @GetMapping("/me")
    public Result<User> me() {
        User u = userMapper.selectById(UserHolder.userId());
        if (u == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return Result.ok(u);
    }
}