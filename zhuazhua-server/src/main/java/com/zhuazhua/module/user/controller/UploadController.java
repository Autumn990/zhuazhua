package com.zhuazhua.module.user.controller;

import cn.hutool.core.io.FileUtil;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.UUID;

@Tag(name = "文件上传")
@RestController
@RequestMapping("/api/upload")
public class UploadController {
    private static final Set<String> EXT = Set.of("jpg", "jpeg", "png", "gif", "webp");
    @Value("${zhuazhua.upload-dir:./uploads}")
    private String uploadDir;

    @Operation(summary = "上传图片，返回可访问的相对 URL")
    @PostMapping
    public Result<String> upload(@RequestParam("file") MultipartFile file) throws IOException {
        String ext = FileUtil.extName(file.getOriginalFilename()).toLowerCase();
        if (!EXT.contains(ext)) {
            throw new BizException("仅支持 jpg/png/gif/webp 图片");
        }
        String day = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        File dest = new File(new File(uploadDir, day).getAbsoluteFile(), name);
        FileUtil.mkParentDirs(dest);
        file.transferTo(dest);
        return Result.ok("/files/" + day + "/" + name);
    }
}