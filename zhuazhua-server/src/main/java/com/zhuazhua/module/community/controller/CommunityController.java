package com.zhuazhua.module.community.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.community.dto.*;
import com.zhuazhua.module.community.service.CommunityService;
import com.zhuazhua.security.Anonymous;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;
import java.util.Map;

@Tag(name = "同城社区")
@RestController
@RequestMapping("/api")
public class CommunityController {
    @Resource
    private CommunityService service;

    @Anonymous
    @Operation(summary = "动态流 tab=recommend/follow/city")
    @GetMapping("/posts")
    public Result<PageResult<PostVO>> feed(@RequestParam(defaultValue = "recommend") String tab,
                                           @RequestParam(required = false) String city,
                                           @RequestParam(defaultValue = "1") int page,
                                           @RequestParam(defaultValue = "10") int size) {
        return Result.ok(service.feed(UserHolder.userId(), tab, city, page, size));
    }

    @Anonymous
    @Operation(summary = "动态详情")
    @GetMapping("/posts/{id}")
    public Result<PostVO> detail(@PathVariable Long id) {
        return Result.ok(service.detail(id, UserHolder.userId()));
    }

    @Operation(summary = "发布动态")
    @PostMapping("/posts")
    public Result<Map<String, Long>> publish(@Validated @RequestBody PostForm f) {
        return Result.ok(Map.of("id", service.publish(UserHolder.userId(), f)));
    }

    @Operation(summary = "删除自己发布的动态")
    @DeleteMapping("/posts/{id}")
    public Result<Void> deletePost(@PathVariable Long id) {
        service.deletePost(UserHolder.userId(), id);
        return Result.ok();
    }

    @Operation(summary = "点赞/取消点赞")
    @PostMapping("/posts/{id}/like")
    public Result<Map<String, Object>> like(@PathVariable Long id) {
        return Result.ok(service.toggleLike(UserHolder.userId(), id));
    }

    @Anonymous
    @Operation(summary = "评论列表")
    @GetMapping("/posts/{id}/comments")
    public Result<PageResult<CommentVO>> comments(@PathVariable Long id, @RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return Result.ok(service.comments(id, page, size));
    }

    @Operation(summary = "发表评论")
    @PostMapping("/posts/{id}/comments")
    public Result<Map<String, Long>> comment(@PathVariable Long id, @Validated @RequestBody CommentForm form) {
        return Result.ok(Map.of("id", service.comment(UserHolder.userId(), id, form.getContent(), form.getParentId())));
    }

    @Operation(summary = "删除自己的评论")
    @DeleteMapping("/posts/{id}/comments/{cid}")
    public Result<Void> deleteComment(@PathVariable Long id, @PathVariable Long cid) {
        service.deleteComment(UserHolder.userId(), id, cid);
        return Result.ok();
    }

    @Operation(summary = "举报动态")
    @PostMapping("/posts/{id}/report")
    public Result<Void> report(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        service.report(UserHolder.userId(), id, body == null ? null : body.get("reason"));
        return Result.ok();
    }

    @Operation(summary = "关注")
    @PostMapping("/follow/{uid}")
    public Result<Void> follow(@PathVariable Long uid) {
        service.follow(UserHolder.userId(), uid);
        return Result.ok();
    }

    @Operation(summary = "取消关注")
    @DeleteMapping("/follow/{uid}")
    public Result<Void> unfollow(@PathVariable Long uid) {
        service.unfollow(UserHolder.userId(), uid);
        return Result.ok();
    }

    @Anonymous
    @Operation(summary = "某用户的关注列表")
    @GetMapping("/users/{uid}/following")
    public Result<PageResult<UserBriefVO>> following(@PathVariable Long uid, @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return Result.ok(service.followList(uid, false, UserHolder.userId(), page, size));
    }

    @Anonymous
    @Operation(summary = "某用户的粉丝列表")
    @GetMapping("/users/{uid}/followers")
    public Result<PageResult<UserBriefVO>> followers(@PathVariable Long uid, @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return Result.ok(service.followList(uid, true, UserHolder.userId(), page, size));
    }

    @Operation(summary = "与某用户的共同关注")
    @GetMapping("/follow/common/{uid}")
    public Result<List<UserBriefVO>> common(@PathVariable Long uid) {
        return Result.ok(service.commonFollows(UserHolder.userId(), uid));
    }

    @Anonymous
    @Operation(summary = "用户主页")
    @GetMapping("/users/{uid}/home")
    public Result<UserBriefVO> home(@PathVariable Long uid) {
        return Result.ok(service.home(uid, UserHolder.userId()));
    }

    @Anonymous
    @Operation(summary = "用户发布的动态")
    @GetMapping("/users/{uid}/posts")
    public Result<PageResult<PostVO>> userPosts(@PathVariable Long uid, @RequestParam(defaultValue = "1") int page,
                                                @RequestParam(defaultValue = "10") int size) {
        return Result.ok(service.userPosts(uid, UserHolder.userId(), page, size));
    }
}
