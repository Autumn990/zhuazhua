package com.zhuazhua.module.user.controller;

import com.zhuazhua.common.Result;
import com.zhuazhua.module.user.dto.LoginForm;
import com.zhuazhua.module.user.dto.LoginVO;
import com.zhuazhua.module.user.dto.PasswordLoginForm;
import com.zhuazhua.module.user.dto.RegisterForm;
import com.zhuazhua.module.user.service.AuthService;
import com.zhuazhua.security.Anonymous;
import com.zhuazhua.security.RefreshTokenInterceptor;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.validation.constraints.Pattern;

@Validated
@Tag(name = "认证")
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @Resource
    private AuthService authService;

    @Anonymous
    @Operation(summary = "发送验证码（开发环境 Mock）")
    @PostMapping("/code")
    public Result<Void> code(@RequestParam @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误") String phone) {
        authService.sendCode(phone);
        return Result.ok();
    }

    @Anonymous
    @Operation(summary = "手机号+验证码登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Validated @RequestBody LoginForm form) {
        return Result.ok(authService.login(form));
    }

    @Anonymous
    @Operation(summary = "获取注册图片验证码（Base64）")
    @GetMapping("/captcha")
    public Result<java.util.Map<String, String>> captcha() {
        return Result.ok(authService.generateCaptcha());
    }

    @Anonymous
    @Operation(summary = "用户名+密码注册")
    @PostMapping("/register")
    public Result<LoginVO> register(@Validated @RequestBody RegisterForm form) {
        return Result.ok(authService.register(form));
    }

    @Anonymous
    @Operation(summary = "用户名+密码登录")
    @PostMapping("/login-password")
    public Result<LoginVO> loginByPassword(@Validated @RequestBody PasswordLoginForm form) {
        return Result.ok(authService.loginByPassword(form));
    }

    @Operation(summary = "退出登录")
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest req) {
        authService.logout(RefreshTokenInterceptor.extractToken(req));
        return Result.ok();
    }
}