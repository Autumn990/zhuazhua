package com.zhuazhua.module.shelter.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.shelter.entity.AuditLog;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.AuditLogMapper;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.shelter.service.ShelterService;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@Tag(name = "平台管理-认证审批与账号治理")
@RequireRole(LoginUser.ROLE_PLATFORM_ADMIN)
@RestController
@RequestMapping("/admin/platform")
public class AdminPlatformController {
    @Resource
    private ShelterMapper shelterMapper;
    @Resource
    private ShelterService shelterService;
    @Resource
    private UserMapper userMapper;
    @Resource
    private AuditLogMapper auditLogMapper;

    @Operation(summary = "救助站认证申请列表")
    @GetMapping("/shelters/certs")
    public Result<List<Shelter>> shelterCerts(@RequestParam(required = false) Integer certStatus) {
        return Result.ok(shelterMapper.selectList(new LambdaQueryWrapper<Shelter>()
                .eq(certStatus != null, Shelter::getCertStatus, certStatus)
                .orderByAsc(Shelter::getId)));
    }

    @Operation(summary = "审核救助站认证：approve=true 通过(2) / false 驳回(0)")
    @PostMapping("/shelters/{id}/cert/review")
    public Result<Void> reviewCert(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        if (body == null || !body.containsKey("approve")) {
            throw new BizException("请指定 approve 参数");
        }
        boolean approve = Boolean.parseBoolean(String.valueOf(body.get("approve")));
        String remark = body.get("remark") == null ? null : String.valueOf(body.get("remark"));
        shelterService.reviewCert(id, approve, remark);
        return Result.ok();
    }

    @Operation(summary = "全站用户分页列表（平台超管治理）")
    @GetMapping("/users")
    public Result<PageResult<User>> users(@RequestParam(required = false) String keyword,
                                          @RequestParam(required = false) String role,
                                          @RequestParam(required = false) Integer status,
                                          @RequestParam(defaultValue = "1") int page,
                                          @RequestParam(defaultValue = "10") int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        LambdaQueryWrapper<User> qw = new LambdaQueryWrapper<User>()
                .eq(StringUtils.hasText(role), User::getRole, role)
                .eq(status != null, User::getStatus, status)
                .orderByDesc(User::getId);
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            qw.and(w -> w.like(User::getUsername, kw)
                    .or().like(User::getNickname, kw)
                    .or().like(User::getPhone, kw));
        }
        return Result.ok(PageResult.of(userMapper.selectPage(new Page<>(p, s), qw)));
    }

    @Operation(summary = "启用(1)/禁用(0)用户账号并联动踢下线")
    @PostMapping("/users/{id}/status")
    public Result<Void> userStatus(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        if (body == null || !body.containsKey("status")) {
            throw new BizException("请指定 status 参数");
        }
        int status;
        try {
            status = Integer.parseInt(String.valueOf(body.get("status")));
        } catch (NumberFormatException e) {
            throw new BizException("status 必须是 0 或 1");
        }
        String remark = body.get("remark") == null ? null : String.valueOf(body.get("remark"));
        shelterService.updateUserStatus(id, status, remark);
        return Result.ok();
    }

    @Operation(summary = "敏感操作审计日志分页查询")
    @GetMapping("/audit-logs")
    public Result<PageResult<AuditLog>> auditLogs(@RequestParam(required = false) String action,
                                                  @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        int p = Math.max(page, 1);
        int s = Math.min(Math.max(size, 1), 50);
        LambdaQueryWrapper<AuditLog> qw = new LambdaQueryWrapper<AuditLog>()
                .eq(StringUtils.hasText(action), AuditLog::getAction, action)
                .orderByDesc(AuditLog::getId);
        return Result.ok(PageResult.of(auditLogMapper.selectPage(new Page<>(p, s), qw)));
    }
}
