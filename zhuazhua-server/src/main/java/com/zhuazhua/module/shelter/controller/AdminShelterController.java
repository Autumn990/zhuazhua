package com.zhuazhua.module.shelter.controller;

import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.service.ShelterService;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

@Tag(name = "后台-工作台/统计/设置")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin")
public class AdminShelterController {
    @javax.annotation.Resource
    private ShelterService service;
    @Autowired(required = false)
    private StringRedisTemplate redis;
    @Value("${zhuazhua.private-upload-dir:./private-uploads}")
    private String privateUploadDir = "./private-uploads";

    @Operation(summary = "工作台 KPI")
    @GetMapping("/dashboard")
    public Result<Map<String, Object>> dashboard() {
        return Result.ok(service.dashboard());
    }

    @Operation(summary = "近 N 日趋势（默认 30）")
    @GetMapping("/stats/trend")
    public Result<List<Map<String, Object>>> trend(@RequestParam(defaultValue = "30") int days) {
        return Result.ok(service.trend(days));
    }

    @Operation(summary = "类别分布")
    @GetMapping("/stats/category")
    public Result<Map<String, Object>> category() {
        return Result.ok(service.category());
    }

    @Operation(summary = "用户管理：与本站有业务往来的用户")
    @GetMapping("/users")
    public Result<List<User>> users(@RequestParam(required = false) String keyword) {
        return Result.ok(service.relatedUsers(keyword));
    }

    @Operation(summary = "救助站资料")
    @GetMapping("/shelter")
    public Result<Shelter> profile() {
        return Result.ok(service.profile(UserHolder.requireShelterId()));
    }

    @Operation(summary = "更新救助站资料")
    @PutMapping("/shelter")
    public Result<Shelter> update(@RequestBody Shelter s) {
        return Result.ok(service.updateProfile(UserHolder.requireShelterId(), s));
    }

    @Operation(summary = "提交认证材料")
    @PostMapping("/shelter/cert")
    public Result<Void> cert(@RequestBody(required = false) Map<String, String> body) {
        service.submitCert(UserHolder.requireShelterId(), body == null ? null : body.get("certImage"));
        return Result.ok();
    }

    @RequireRole({LoginUser.ROLE_SHELTER_ADMIN, LoginUser.ROLE_PLATFORM_ADMIN})
    @Operation(summary = "鉴权读取私有认证材料图片（仅本救助站管理员或平台管理员）")
    @GetMapping("/shelter/cert/file/{day}/{filename:.+}")
    public ResponseEntity<Resource> certFile(@PathVariable String day, @PathVariable String filename) {
        if (!day.matches("\\d{8}") || !filename.matches("[a-zA-Z0-9_-]+\\.(jpg|jpeg|png|gif|webp)")) {
            throw new BizException(ErrorCode.BAD_REQUEST, "非法文件路径");
        }
        LoginUser u = UserHolder.get();
        if (u == null || !LoginUser.ROLE_PLATFORM_ADMIN.equals(u.getRole())) {
            Long sid = UserHolder.requireShelterId();
            String urlPath = "/admin/shelter/cert/file/" + day + "/" + filename;
            Shelter sh = service.profile(sid);
            boolean ownsSubmitted = sh != null && urlPath.equals(sh.getCertImage());
            String ownerTag = redis == null ? null : redis.opsForValue().get("cert:owner:" + day + "/" + filename);
            boolean ownsUploaded = String.valueOf(sid).equals(ownerTag);
            if (!ownsSubmitted && !ownsUploaded) {
                throw new BizException(ErrorCode.FORBIDDEN, "无权访问其他救助站的认证材料");
            }
        }
        Path root = Paths.get(privateUploadDir).toAbsolutePath().normalize();
        Path target = root.resolve(day).resolve(filename).normalize();
        if (!target.startsWith(root) || !Files.isRegularFile(target)) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在");
        }
        String ct = filename.endsWith(".png") ? "image/png"
                : filename.endsWith(".gif") ? "image/gif"
                : filename.endsWith(".webp") ? "image/webp" : "image/jpeg";
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ct))
                .body(new FileSystemResource(target));
    }
}
