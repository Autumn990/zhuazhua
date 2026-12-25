package com.zhuazhua.module.community.controller;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.CityUtils;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.community.entity.Post;
import com.zhuazhua.module.community.entity.PostReport;
import com.zhuazhua.module.community.mapper.PostMapper;
import com.zhuazhua.module.community.mapper.PostReportMapper;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "后台-社区内容管理")
@RequireRole({LoginUser.ROLE_SHELTER_ADMIN, LoginUser.ROLE_PLATFORM_ADMIN})
@RestController
@RequestMapping("/admin/posts")
public class AdminPostController {
    @Resource
    private PostMapper postMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private MessageService messageService;
    @Autowired(required = false)
    private ShelterMapper shelterMapper;
    @Autowired(required = false)
    private PostReportMapper reportMapper;
    @Autowired(required = false)
    private AuditLogService auditLogService;

    @Data
    public static class AdminPostVO {
        private Long id;
        private Long userId;
        private String nickname;
        private String content;
        private List<String> images;
        private String city;
        private String topic;
        private Integer likeCount;
        private Integer commentCount;
        private Integer status;
        private LocalDateTime createTime;
    }

    @Operation(summary = "社区内容分页列表（PLATFORM_ADMIN 全站可见，SHELTER_ADMIN 仅限本站所在城市）")
    @GetMapping
    public Result<PageResult<AdminPostVO>> list(@RequestParam(required = false) Integer status,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String city,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        String restrictedCity = resolveRestrictedCity();
        LambdaQueryWrapper<Post> qw = new LambdaQueryWrapper<Post>()
                .eq(status != null, Post::getStatus, status)
                .like(StringUtils.hasText(keyword), Post::getContent, keyword)
                .orderByDesc(Post::getCreateTime);
        if (restrictedCity != null) {
            qw.in(Post::getCity, List.of(restrictedCity, restrictedCity + "市"));
        } else if (StringUtils.hasText(city)) {
            String norm = CityUtils.normalize(city);
            qw.in(Post::getCity, List.of(norm, norm + "市"));
        }
        Page<Post> p = postMapper.selectPage(new Page<>(page, size), qw);
        Set<Long> uids = p.getRecords().stream().map(Post::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = uids.isEmpty() ? Map.of() : userMapper.selectBatchIds(uids).stream()
                .collect(Collectors.toMap(User::getId, x -> x));
        List<AdminPostVO> list = new ArrayList<>();
        for (Post post : p.getRecords()) {
            AdminPostVO v = new AdminPostVO();
            v.setId(post.getId());
            v.setUserId(post.getUserId());
            User u = users.get(post.getUserId());
            v.setNickname(u == null ? null : u.getNickname());
            v.setContent(post.getContent());
            v.setImages(post.getImagesJson() == null ? new ArrayList<>() : JSONUtil.toList(post.getImagesJson(), String.class));
            v.setCity(post.getCity());
            v.setTopic(post.getTopic());
            v.setLikeCount(post.getLikeCount());
            v.setCommentCount(post.getCommentCount());
            v.setStatus(post.getStatus());
            v.setCreateTime(post.getCreateTime());
            list.add(v);
        }
        return Result.ok(new PageResult<>(p.getTotal(), list));
    }

    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "下架动态（软删除 status=0），校验管理范围并记录审计日志")
    @DeleteMapping("/{id}")
    public Result<Void> takedown(@PathVariable Long id, @RequestParam(required = false) String reason) {
        Post post = postMapper.selectById(id);
        if (post == null || post.getStatus() == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已下架");
        }
        String restrictedCity = resolveRestrictedCity();
        if (restrictedCity != null) {
            String postCity = CityUtils.normalize(post.getCity());
            if (!restrictedCity.equals(postCity)) {
                throw new BizException(ErrorCode.FORBIDDEN, "无权下架非本城市社区动态");
            }
        }
        int n = postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, id).eq(Post::getStatus, 1).set(Post::getStatus, 0));
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已下架");
        }
        // 联动关闭同帖待处理举报
        if (reportMapper != null) {
            reportMapper.update(null, new LambdaUpdateWrapper<PostReport>()
                    .eq(PostReport::getPostId, id)
                    .eq(PostReport::getStatus, 0)
                    .set(PostReport::getStatus, 1)
                    .set(PostReport::getHandleRemark, StringUtils.hasText(reason) ? reason.trim() : "动态已下架，自动结案")
                    .set(PostReport::getHandlerId, UserHolder.userId())
                    .set(PostReport::getHandleTime, LocalDateTime.now()));
        }
        if (auditLogService != null) {
            auditLogService.record("TAKEDOWN_POST", "post:" + id,
                    "postCity=" + post.getCity() + " reason=" + (reason == null ? "" : reason));
        }
        String tip = StringUtils.hasText(reason) ? "原因：" + reason.trim() : "如有疑问请联系救助站管理员";
        messageService.send(post.getUserId(), "SYSTEM", "您的动态已被管理员下架", tip, post.getId());
        return Result.ok();
    }

    /** 平台超管返回 null（全站可见）；救助站管理员强制返回所属救助站所在城市简称。 */
    private String resolveRestrictedCity() {
        LoginUser u = UserHolder.get();
        if (u != null && LoginUser.ROLE_PLATFORM_ADMIN.equals(u.getRole())) {
            return null;
        }
        Long shelterId = UserHolder.requireShelterId();
        if (shelterMapper == null) {
            throw new BizException(ErrorCode.FORBIDDEN, "无法校验管理员归属城市");
        }
        Shelter sh = shelterMapper.selectById(shelterId);
        String city = sh == null ? null : CityUtils.cityOfAddress(sh.getAddress());
        if (!StringUtils.hasText(city)) {
            throw new BizException(ErrorCode.FORBIDDEN, "救助站未配置有效城市地址，请联系平台管理员");
        }
        return city;
    }
}
