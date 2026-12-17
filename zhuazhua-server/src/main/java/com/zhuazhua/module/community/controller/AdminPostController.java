package com.zhuazhua.module.community.controller;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.community.entity.Post;
import com.zhuazhua.module.community.mapper.PostMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Tag(name = "后台-社区内容管理")
@RestController
@RequestMapping("/admin/posts")
public class AdminPostController {
    @Resource
    private PostMapper postMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private MessageService messageService;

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

    @Operation(summary = "社区内容分页列表，status: 1正常 0已下架；支持内容关键词/城市筛选")
    @GetMapping
    public Result<PageResult<AdminPostVO>> list(@RequestParam(required = false) Integer status,
                                                @RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String city,
                                                @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        Page<Post> p = postMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Post>()
                .eq(status != null, Post::getStatus, status)
                .eq(StringUtils.hasText(city), Post::getCity, city)
                .like(StringUtils.hasText(keyword), Post::getContent, keyword)
                .orderByDesc(Post::getCreateTime));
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

    @Operation(summary = "下架动态（软删除 status=0）并通知作者")
    @DeleteMapping("/{id}")
    public Result<Void> takedown(@PathVariable Long id) {
        int n = postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, id).eq(Post::getStatus, 1).set(Post::getStatus, 0));
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已下架");
        }
        Post post = postMapper.selectById(id);
        if (post != null) {
            messageService.send(post.getUserId(), "SYSTEM", "您的动态已被管理员下架", "如有疑问请联系救助站管理员", post.getId());
        }
        return Result.ok();
    }
}
