package com.zhuazhua.module.pet.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.entity.AdoptionNotice;
import com.zhuazhua.module.pet.mapper.AdoptionNoticeMapper;
import com.zhuazhua.module.pet.service.NoticeService;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@Tag(name = "后台-领养须知")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin/notice")
public class AdminNoticeController {
    @Resource
    private NoticeService noticeService;
    @Resource
    private AdoptionNoticeMapper noticeMapper;

    @Operation(summary = "发布新版领养须知（先写库后删缓存）")
    @PostMapping("/publish")
    public Result<AdoptionNotice> publish(@RequestBody(required = false) Map<String, String> body) {
        String content = body == null ? null : body.get("content");
        if (content == null || content.trim().isEmpty()) {
            throw new BizException("领养须知内容不能为空");
        }
        return Result.ok(noticeService.publish(UserHolder.requireShelterId(), content.trim()));
    }

    @Operation(summary = "须知版本历史")
    @GetMapping
    public Result<List<AdoptionNotice>> history() {
        return Result.ok(noticeMapper.selectList(new LambdaQueryWrapper<AdoptionNotice>()
                .orderByDesc(AdoptionNotice::getVersionNo)));
    }
}
