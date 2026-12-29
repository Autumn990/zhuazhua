package com.zhuazhua.module.community.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.community.entity.Post;
import com.zhuazhua.module.community.entity.PostReport;
import com.zhuazhua.module.community.mapper.PostMapper;
import com.zhuazhua.module.community.mapper.PostReportMapper;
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
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Tag(name = "后台-社区违规治理")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin/reports")
public class AdminCommunityController {
    @Resource
    private PostReportMapper reportMapper;
    @Resource
    private PostMapper postMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private MessageService messageService;
    @Autowired(required = false)
    private AuditLogService auditLogService;

    @Data
    public static class ReportVO {
        private PostReport report;
        private String postContent;
        private Integer postStatus;
        private String postAuthor;
        private String reporter;
    }

    @Operation(summary = "举报列表 status: 0待处理 1已下架 2已驳回；批量加载消除 3N+1")
    @GetMapping
    public Result<PageResult<ReportVO>> list(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        Page<PostReport> p = reportMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<PostReport>()
                .eq(status != null, PostReport::getStatus, status).orderByDesc(PostReport::getCreateTime));
        List<PostReport> records = p.getRecords();
        if (records.isEmpty()) {
            return Result.ok(new PageResult<>(p.getTotal(), Collections.emptyList()));
        }
        Set<Long> postIds = records.stream().map(PostReport::getPostId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Post> posts = postIds.isEmpty() ? Collections.emptyMap()
                : postMapper.selectBatchIds(postIds).stream().collect(Collectors.toMap(Post::getId, x -> x));
        Set<Long> userIds = new HashSet<>();
        records.stream().map(PostReport::getReporterId).filter(Objects::nonNull).forEach(userIds::add);
        posts.values().stream().map(Post::getUserId).filter(Objects::nonNull).forEach(userIds::add);
        Map<Long, User> users = userIds.isEmpty() ? Collections.emptyMap()
                : userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(User::getId, x -> x));

        List<ReportVO> list = new ArrayList<>();
        for (PostReport r : records) {
            ReportVO v = new ReportVO();
            v.setReport(r);
            Post post = posts.get(r.getPostId());
            if (post != null) {
                v.setPostContent(post.getContent());
                v.setPostStatus(post.getStatus());
                User a = users.get(post.getUserId());
                v.setPostAuthor(a == null ? null : a.getNickname());
            }
            User rp = users.get(r.getReporterId());
            v.setReporter(rp == null ? null : rp.getNickname());
            list.add(v);
        }
        return Result.ok(new PageResult<>(p.getTotal(), list));
    }

    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "处理举报：action=takedown 下架动态（联动关闭同帖待处理举报） / dismiss 驳回举报")
    @PostMapping("/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        if (body == null) {
            throw new BizException("请求体不能为空");
        }
        PostReport r = reportMapper.selectById(id); // 租户拦截器：非本站举报读取不到
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "举报不存在");
        }
        String action = body.get("action");
        String remark = body.get("remark");
        if (remark != null && remark.length() > 300) {
            throw new BizException("处理备注最多 300 字");
        }
        int to;
        if ("takedown".equals(action)) {
            to = 1;
        } else if ("dismiss".equals(action)) {
            to = 2;
        } else {
            throw new BizException("action 只能是 takedown 或 dismiss");
        }
        LocalDateTime now = LocalDateTime.now();
        int n = reportMapper.update(null, new LambdaUpdateWrapper<PostReport>()
                .eq(PostReport::getId, id).eq(PostReport::getStatus, 0)
                .set(PostReport::getStatus, to).set(PostReport::getHandleRemark, remark)
                .set(PostReport::getHandlerId, UserHolder.userId()).set(PostReport::getHandleTime, now));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该举报已被处理");
        }
        if (to == 1) {
            Post post = postMapper.selectById(r.getPostId());
            postMapper.update(null, new LambdaUpdateWrapper<Post>().eq(Post::getId, r.getPostId()).set(Post::getStatus, 0));
            // 联动关闭同一动态的其他待处理举报，避免重复工单堆积
            reportMapper.update(null, new LambdaUpdateWrapper<PostReport>()
                    .eq(PostReport::getPostId, r.getPostId())
                    .eq(PostReport::getStatus, 0)
                    .set(PostReport::getStatus, 1)
                    .set(PostReport::getHandleRemark, "关联举报已下架该动态，自动结案")
                    .set(PostReport::getHandlerId, UserHolder.userId())
                    .set(PostReport::getHandleTime, now));
            if (post != null) {
                messageService.send(post.getUserId(), "SYSTEM", "您的动态因违规已被下架", "原因：" + r.getReason(), post.getId());
            }
        }
        if (auditLogService != null) {
            auditLogService.record("HANDLE_REPORT", "report:" + id, "postId=" + r.getPostId() + " action=" + action);
        }
        return Result.ok();
    }
}
