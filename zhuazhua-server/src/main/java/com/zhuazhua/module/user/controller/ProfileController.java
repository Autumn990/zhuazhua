package com.zhuazhua.module.user.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.user.dto.ChangePasswordForm;
import com.zhuazhua.module.user.dto.SignVO;
import com.zhuazhua.module.user.dto.UpdateProfileForm;
import com.zhuazhua.module.user.entity.Message;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.AuthService;
import com.zhuazhua.module.user.service.MessageService;
import com.zhuazhua.module.user.service.SignService;
import com.zhuazhua.security.SessionKeys;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import com.zhuazhua.security.RefreshTokenInterceptor;
import java.util.Map;

@Tag(name = "个人中心：资料/签到/消息")
@RestController
@RequestMapping("/api")
public class ProfileController {
    @Resource
    private UserMapper userMapper;
    @Resource
    private SignService signService;
    @Resource
    private MessageService messageService;
    @Resource
    private AuthService authService;
    @Resource
    private StringRedisTemplate redis;

    @Operation(summary = "编辑个人资料")
    @PutMapping("/user/me")
    public Result<User> update(@Validated @RequestBody UpdateProfileForm f, HttpServletRequest req) {
        User u = new User();
        u.setId(UserHolder.userId());
        String nickname = f.getNickname() == null ? null : f.getNickname().trim();
        u.setNickname(nickname);
        u.setAvatar(f.getAvatar());
        u.setGender(f.getGender());
        u.setCity(f.getCity());
        u.setBio(f.getBio());
        userMapper.updateById(u);
        if (nickname != null) {
            String tokenKey = SessionKeys.TOKEN_PREFIX + RefreshTokenInterceptor.extractToken(req);
            if (Boolean.TRUE.equals(redis.hasKey(tokenKey))) {
                redis.opsForHash().put(tokenKey, "nickname", nickname);
            }
        }
        return Result.ok(userMapper.selectById(u.getId()));
    }

    @Operation(summary = "修改登录密码（成功后需重新登录）")
    @PostMapping("/user/password")
    public Result<Void> changePassword(@Validated @RequestBody ChangePasswordForm f) {
        authService.changePassword(UserHolder.userId(), f);
        return Result.ok();
    }

    @Operation(summary = "每日签到")
    @PostMapping("/user/sign")
    public Result<SignVO> sign() {
        return Result.ok(signService.sign(UserHolder.userId()));
    }

    @Operation(summary = "签到信息（含本月签到日）")
    @GetMapping("/user/sign/info")
    public Result<SignVO> signInfo() {
        return Result.ok(signService.info(UserHolder.userId()));
    }

    @Operation(summary = "消息列表，type: SYSTEM/ADOPTION/ORDER/INTERACT")
    @GetMapping("/messages")
    public Result<PageResult<Message>> messages(@RequestParam(required = false) String type,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return Result.ok(messageService.page(UserHolder.userId(), type, page, size));
    }

    @Operation(summary = "未读消息数（含分类汇总 byType）")
    @GetMapping("/messages/unread-count")
    public Result<Map<String, Object>> unread() {
        return Result.ok(messageService.unreadSummary(UserHolder.userId()));
    }

    @Operation(summary = "标记单条已读")
    @PostMapping("/messages/{id}/read")
    public Result<Void> read(@PathVariable Long id) {
        messageService.markRead(UserHolder.userId(), id);
        return Result.ok();
    }

    @Operation(summary = "全部已读")
    @PostMapping("/messages/read-all")
    public Result<Void> readAll() {
        messageService.readAll(UserHolder.userId());
        return Result.ok();
    }
}