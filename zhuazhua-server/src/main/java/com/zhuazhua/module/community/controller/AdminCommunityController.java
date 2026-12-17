package com.zhuazhua.module.community.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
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
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.Data;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Tag(name = "后台-社区违规治理")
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

    @Data
    public static class ReportVO {
        private PostReport report;
        private String postContent;
        private Integer postStatus;
        private String postAuthor;
        private String reporter;
    }

    @Operation(summary = "举报列表（A10）status: 0待处理 1已下架 2已驳回；自动隔离到本救助站")
    @GetMapping
    public Result<PageResult<ReportVO>> list(@RequestParam(required = false) Integer status,
                                             @RequestParam(defaultValue = "1") int page,
                                             @RequestParam(defaultValue = "10") int size) {
        Page<PostReport> p = reportMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<PostReport>()
                .eq(status != null, PostReport::getStatus, status).orderByDesc(PostReport::getCreateTime));
        List<ReportVO> list = new ArrayList<>();
        for (PostReport r : p.getRecords()) {
            ReportVO v = new ReportVO();
            v.setReport(r);
            Post post = postMapper.selectById(r.getPostId());
            if (post != null) {
                v.setPostContent(post.getContent());
                v.setPostStatus(post.getStatus());
                User a = userMapper.selectById(post.getUserId());
                v.setPostAuthor(a == null ? null : a.getNickname());
            }
            User rp = userMapper.selectById(r.getReporterId());
            v.setReporter(rp == null ? null : rp.getNickname());
            list.add(v);
        }
        return Result.ok(new PageResult<>(p.getTotal(), list));
    }

    @Transactional(rollbackFor = Exception.class)
    @Operation(summary = "处理举报：action=takedown 下架动态 / dismiss 驳回举报")
    @PostMapping("/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @RequestBody Map<String, String> body) {
        PostReport r = reportMapper.selectById(id); // 租户拦截器：非本站举报读取不到
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "举报不存在");
        }
        String action = body.get("action");
        int to;
        if ("takedown".equals(action)) {
            to = 1;
        } else if ("dismiss".equals(action)) {
            to = 2;
        } else {
            throw new BizException("action 只能是 takedown 或 dismiss");
        }
        int n = reportMapper.update(null, new LambdaUpdateWrapper<PostReport>()
                .eq(PostReport::getId, id).eq(PostReport::getStatus, 0)
                .set(PostReport::getStatus, to).set(PostReport::getHandleRemark, body.get("remark"))
                .set(PostReport::getHandlerId, UserHolder.userId()).set(PostReport::getHandleTime, java.time.LocalDateTime.now()));
        if (n == 0) {
            throw new BizException(ErrorCode.CONFLICT, "该举报已被处理");
        }
        if (to == 1) {
            Post post = postMapper.selectById(r.getPostId());
            postMapper.update(null, new LambdaUpdateWrapper<Post>().eq(Post::getId, r.getPostId()).set(Post::getStatus, 0));
            if (post != null) {
                messageService.send(post.getUserId(), "SYSTEM", "您的动态因违规已被下架", "原因：" + r.getReason(), post.getId());
            }
        }
        return Result.ok();
    }
}