package com.zhuazhua.module.user.controller;

import cn.hutool.core.io.FileUtil;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.Result;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;

@Tag(name = "文件上传")
@RestController
@RequestMapping("/api/upload")
public class UploadController {
    private static final Set<String> EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    private static final long MAX_SIZE = 5L * 1024 * 1024;
    private static final DefaultRedisScript<Long> INCR_EXPIRE = new DefaultRedisScript<>();

    static {
        INCR_EXPIRE.setLocation(new ClassPathResource("lua/incr-expire.lua"));
        INCR_EXPIRE.setResultType(Long.class);
    }
    @Value("${zhuazhua.upload-dir:./uploads}")
    private String uploadDir;
    @Value("${zhuazhua.private-upload-dir:./private-uploads}")
    private String privateUploadDir = "./private-uploads";
    @Value("${zhuazhua.upload.rate-limit-per-minute:30}")
    private int rateLimitPerMinute = 30;
    @Autowired(required = false)
    private StringRedisTemplate redis;

    @Operation(summary = "上传公开图片，返回可访问的相对 URL")
    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file) throws IOException {
        return saveImage(file, uploadDir, "/files/");
    }

    @RequireRole({LoginUser.ROLE_SHELTER_ADMIN, LoginUser.ROLE_PLATFORM_ADMIN})
    @Operation(summary = "上传救助站私有认证材料（不暴露于公开 /files/**）")
    @PostMapping("/cert")
    public Result<String> uploadCert(@RequestParam("file") MultipartFile file) throws IOException {
        Result<String> res = saveImage(file, privateUploadDir, "/admin/shelter/cert/file/");
        String url = res.getData();
        LoginUser cur = UserHolder.get();
        Long shelterId = cur == null ? null : cur.getShelterId();
        if (redis != null && shelterId != null && url != null && url.startsWith("/admin/shelter/cert/file/")) {
            String rel = url.substring("/admin/shelter/cert/file/".length());
            redis.opsForValue().set("cert:owner:" + rel, String.valueOf(shelterId), Duration.ofDays(1));
        }
        return res;
    }

    private Result<String> saveImage(MultipartFile file, String baseDir, String urlPrefix) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new BizException("上传文件不能为空");
        }
        checkRateLimit();
        if (file.getSize() > MAX_SIZE) {
            throw new BizException("图片大小不能超过 5MB");
        }
        String rawName = file.getOriginalFilename();
        String rawExt = rawName == null ? null : FileUtil.extName(rawName);
        String ext = rawExt == null ? "" : rawExt.toLowerCase();
        if (!EXT.contains(ext)) {
            throw new BizException("仅支持 jpg/png/gif/webp 图片");
        }
        byte[] content = file.getBytes();
        if (!matchesImageSignature(ext, content)) {
            throw new BizException("图片内容与文件类型不匹配");
        }
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File dest = new File(new File(baseDir, day).getAbsoluteFile(), name);
        FileUtil.mkParentDirs(dest);
        Files.write(dest.toPath(), content);
        return Result.ok(urlPrefix + day + "/" + name);
    }

    private void checkRateLimit() {
        Long uid = UserHolder.userId();
        if (redis == null || uid == null || rateLimitPerMinute <= 0) {
            return;
        }
        String key = "upload:rl:" + uid;
        Long cnt = redis.execute(INCR_EXPIRE, Collections.singletonList(key), "60");
        if (cnt != null && cnt > rateLimitPerMinute) {
            throw new BizException("上传过于频繁，请稍后再试");
        }
    }

    private boolean matchesImageSignature(String ext, byte[] b) {
        if ("jpg".equals(ext) || "jpeg".equals(ext)) {
            return b.length >= 3 && (b[0] & 0xff) == 0xff && (b[1] & 0xff) == 0xd8 && (b[2] & 0xff) == 0xff;
        }
        if ("png".equals(ext)) {
            byte[] signature = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
            return b.length >= signature.length && Arrays.equals(Arrays.copyOf(b, signature.length), signature);
        }
        if ("gif".equals(ext)) {
            return b.length >= 6 && (new String(b, 0, 6, StandardCharsets.US_ASCII).equals("GIF87a")
                    || new String(b, 0, 6, StandardCharsets.US_ASCII).equals("GIF89a"));
        }
        return "webp".equals(ext) && b.length >= 12
                && "RIFF".equals(new String(b, 0, 4, StandardCharsets.US_ASCII))
                && "WEBP".equals(new String(b, 8, 4, StandardCharsets.US_ASCII));
    }
}
