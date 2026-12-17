package com.zhuazhua.module.community.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.community.dto.*;
import com.zhuazhua.module.community.entity.*;
import com.zhuazhua.module.community.mapper.*;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CommunityService {
    @Resource
    private PostMapper postMapper;
    @Resource
    private PostLikeMapper likeMapper;
    @Resource
    private PostCommentMapper commentMapper;
    @Resource
    private FollowMapper followMapper;
    @Resource
    private PostReportMapper reportMapper;
    @Resource
    private UserMapper userMapper;
    @Resource
    private MessageService messageService;
    @Value("${zhuazhua.report.default-shelter-id:1}")
    private Long defaultReportShelterId;

    // ---------------- 动态 ----------------

    /** tab: recommend 推荐(热度+时间) / follow 关注 / city 同城。me 可为 null(游客)。 */
    public PageResult<PostVO> feed(Long me, String tab, String city, int page, int size) {
        LambdaQueryWrapper<Post> w = new LambdaQueryWrapper<Post>().eq(Post::getStatus, 1);
        if ("follow".equals(tab)) {
            if (me == null) {
                return new PageResult<>(0, new ArrayList<>());
            }
            List<Long> ids = followingIds(me);
            if (ids.isEmpty()) {
                return new PageResult<>(0, new ArrayList<>());
            }
            w.in(Post::getUserId, ids).orderByDesc(Post::getCreateTime);
        } else if ("city".equals(tab)) {
            String c = StringUtils.hasText(city) ? city : me == null ? null : userMapper.selectById(me).getCity();
            if (!StringUtils.hasText(c)) {
                // 游客未指定城市时不返回全量动态，由前端引导登录或选择城市
                return new PageResult<>(0, new ArrayList<>());
            }
            w.eq(Post::getCity, c).orderByDesc(Post::getCreateTime);
        } else {
            w.last("ORDER BY (like_count * 2 + comment_count) DESC, create_time DESC");
        }
        Page<Post> p = postMapper.selectPage(new Page<>(page, size), w);
        return new PageResult<>(p.getTotal(), toVOs(p.getRecords(), me));
    }

    public PageResult<PostVO> userPosts(Long uid, Long me, int page, int size) {
        Page<Post> p = postMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Post>()
                .eq(Post::getUserId, uid).eq(Post::getStatus, 1).orderByDesc(Post::getCreateTime));
        return new PageResult<>(p.getTotal(), toVOs(p.getRecords(), me));
    }

    public PostVO detail(Long id, Long me) {
        Post p = postMapper.selectById(id);
        if (p == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已被删除");
        }
        return toVOs(List.of(p), me).get(0);
    }

    public Long publish(Long uid, PostForm f) {
        List<String> images = new ArrayList<>();
        if (f.getImages() != null) {
            for (String img : f.getImages()) {
                if (StringUtils.hasText(img) && !images.contains(img.trim())) {
                    images.add(img.trim());
                }
            }
        }
        // 用户选定的封面放到首位：列表页只展示第一张，详情页按此顺序展示全部图片
        if (StringUtils.hasText(f.getCover())) {
            String cover = f.getCover().trim();
            if (images.remove(cover)) {
                images.add(0, cover);
            }
        }
        Post p = new Post();
        p.setUserId(uid);
        p.setContent(f.getContent());
        p.setImagesJson(images.isEmpty() ? null : JSONUtil.toJsonStr(images));
        p.setCity(StringUtils.hasText(f.getCity()) ? f.getCity() : userMapper.selectById(uid).getCity());
        p.setTopic(f.getTopic());
        p.setLikeCount(0);
        p.setCommentCount(0);
        p.setStatus(1);
        postMapper.insert(p);
        return p.getId();
    }

    /** 仅作者本人可删除自己的动态（软删除 status=0）。 */
    public void deletePost(Long uid, Long postId) {
        int n = postMapper.update(null, new LambdaUpdateWrapper<Post>()
                .eq(Post::getId, postId).eq(Post::getUserId, uid).eq(Post::getStatus, 1)
                .set(Post::getStatus, 0));
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或无权删除");
        }
    }

    /** 仅评论作者本人可删除自己的评论（软删除并扣减评论数）。 */
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long uid, Long postId, Long commentId) {
        int n = commentMapper.update(null, new LambdaUpdateWrapper<PostComment>()
                .eq(PostComment::getId, commentId).eq(PostComment::getPostId, postId)
                .eq(PostComment::getUserId, uid).eq(PostComment::getStatus, 1)
                .set(PostComment::getStatus, 0));
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "评论不存在或无权删除");
        }
        changeCount(postId, "comment_count", -1);
    }

    /** 点赞/取消点赞(切换)。(post_id,user_id) 唯一键保证并发不重复计数。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleLike(Long uid, Long postId) {
        // 锁定动态行，串行化同一动态的并发点赞/取消，避免 post_like 唯一索引间隙锁与 post 行锁交叉死锁
        Post post = postMapper.selectOne(new LambdaQueryWrapper<Post>()
                .eq(Post::getId, postId).last("FOR UPDATE"));
        if (post == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在");
        }
        int removed = likeMapper.delete(new LambdaQueryWrapper<PostLike>().eq(PostLike::getPostId, postId).eq(PostLike::getUserId, uid));
        boolean liked;
        if (removed > 0) {
            changeCount(postId, "like_count", -1);
            liked = false;
        } else {
            PostLike l = new PostLike();
            l.setPostId(postId);
            l.setUserId(uid);
            try {
                likeMapper.insert(l);
                changeCount(postId, "like_count", 1);
                if (!post.getUserId().equals(uid)) {
                    messageService.send(post.getUserId(), "INTERACT", "有人赞了你的动态", userMapper.selectById(uid).getNickname() + " 赞了你的动态", postId);
                }
            } catch (DuplicateKeyException ignore) {
                // 并发重复点赞，视为已点赞
            }
            liked = true;
        }
        int count = postMapper.selectById(postId).getLikeCount();
        return Map.of("liked", liked, "likeCount", count);
    }

    private void changeCount(Long postId, String col, int delta) {
        postMapper.update(null, new LambdaUpdateWrapper<Post>().eq(Post::getId, postId)
                .setSql(col + " = GREATEST(" + col + " + (" + delta + "), 0)"));
    }

    // ---------------- 评论 ----------------

    public PageResult<CommentVO> comments(Long postId, int page, int size) {
        Post post = postMapper.selectById(postId);
        if (post == null || post.getStatus() == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已被删除");
        }
        Page<PostComment> p = commentMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<PostComment>()
                .eq(PostComment::getPostId, postId).eq(PostComment::getStatus, 1).orderByDesc(PostComment::getCreateTime));
        Map<Long, User> users = userMap(p.getRecords().stream().map(PostComment::getUserId).collect(Collectors.toSet()));
        List<CommentVO> list = new ArrayList<>();
        for (PostComment c : p.getRecords()) {
            CommentVO v = new CommentVO();
            v.setId(c.getId());
            v.setUserId(c.getUserId());
            User u = users.get(c.getUserId());
            v.setNickname(u == null ? null : u.getNickname());
            v.setAvatar(u == null ? null : u.getAvatar());
            v.setParentId(c.getParentId());
            v.setContent(c.getContent());
            v.setCreateTime(c.getCreateTime());
            list.add(v);
        }
        return new PageResult<>(p.getTotal(), list);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long comment(Long uid, Long postId, String content, Long parentId) {
        if (!StringUtils.hasText(content) || content.length() > 500) {
            throw new BizException("评论内容为 1-500 字");
        }
        Post post = postMapper.selectById(postId);
        if (post == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在");
        }
        PostComment c = new PostComment();
        c.setPostId(postId);
        c.setUserId(uid);
        c.setParentId(parentId == null ? 0L : parentId);
        c.setContent(content);
        c.setStatus(1);
        commentMapper.insert(c);
        changeCount(postId, "comment_count", 1);
        if (!post.getUserId().equals(uid)) {
            String preview = content.length() > 200 ? content.substring(0, 200) + "…" : content;
            messageService.send(post.getUserId(), "INTERACT", "有人评论了你的动态", userMapper.selectById(uid).getNickname() + "：" + preview, postId);
        }
        return c.getId();
    }

    // ---------------- 关注 ----------------

    public void follow(Long me, Long target) {
        if (me.equals(target)) {
            throw new BizException("不能关注自己");
        }
        if (userMapper.selectById(target) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        Follow f = new Follow();
        f.setUserId(me);
        f.setFollowUserId(target);
        try {
            followMapper.insert(f);
            messageService.send(target, "INTERACT", "你有新的粉丝", userMapper.selectById(me).getNickname() + " 关注了你", me);
        } catch (DuplicateKeyException ignore) {
            // 已关注，幂等
        }
    }

    public void unfollow(Long me, Long target) {
        followMapper.delete(new LambdaQueryWrapper<Follow>().eq(Follow::getUserId, me).eq(Follow::getFollowUserId, target));
    }

    private List<Long> followingIds(Long uid) {
        return followMapper.selectList(new LambdaQueryWrapper<Follow>().eq(Follow::getUserId, uid))
                .stream().map(Follow::getFollowUserId).collect(Collectors.toList());
    }

    /** 关注列表(following)或粉丝列表(followers)。 */
    public PageResult<UserBriefVO> followList(Long uid, boolean followers, Long me, int page, int size) {
        Page<Follow> p = followMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Follow>()
                .eq(followers ? Follow::getFollowUserId : Follow::getUserId, uid).orderByDesc(Follow::getId));
        List<Long> ids = p.getRecords().stream().map(f -> followers ? f.getUserId() : f.getFollowUserId()).collect(Collectors.toList());
        return new PageResult<>(p.getTotal(), briefs(ids, me));
    }

    /** 共同关注：我关注的人 ∩ 对方关注的人。 */
    public List<UserBriefVO> commonFollows(Long me, Long other) {
        Set<Long> mine = new HashSet<>(followingIds(me));
        List<Long> common = followingIds(other).stream().filter(mine::contains).collect(Collectors.toList());
        return briefs(common, me);
    }

    public UserBriefVO home(Long uid, Long me) {
        User u = userMapper.selectById(uid);
        if (u == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        UserBriefVO v = briefs(List.of(uid), me).get(0);
        v.setCity(u.getCity());
        v.setFollowingCount(followMapper.selectCount(new LambdaQueryWrapper<Follow>().eq(Follow::getUserId, uid)));
        v.setFollowerCount(followMapper.selectCount(new LambdaQueryWrapper<Follow>().eq(Follow::getFollowUserId, uid)));
        v.setPostCount(postMapper.selectCount(new LambdaQueryWrapper<Post>().eq(Post::getUserId, uid).eq(Post::getStatus, 1)));
        return v;
    }

    // ---------------- 举报 ----------------

    public void report(Long uid, Long postId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException("请填写举报原因");
        }
        if (postMapper.selectById(postId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在");
        }
        Long dup = reportMapper.selectCount(new LambdaQueryWrapper<PostReport>()
                .eq(PostReport::getPostId, postId).eq(PostReport::getReporterId, uid).eq(PostReport::getStatus, 0));
        if (dup > 0) {
            throw new BizException(ErrorCode.CONFLICT, "您已举报过该动态，请等待处理");
        }
        PostReport r = new PostReport();
        r.setPostId(postId);
        r.setReporterId(uid);
        r.setShelterId(defaultReportShelterId);
        r.setReason(reason);
        r.setStatus(0);
        reportMapper.insert(r);
    }

    // ---------------- 组装 ----------------

    private Map<Long, User> userMap(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        return userMapper.selectBatchIds(ids).stream().collect(Collectors.toMap(User::getId, x -> x));
    }

    private List<UserBriefVO> briefs(List<Long> ids, Long me) {
        Map<Long, User> users = userMap(ids);
        Set<Long> mineFollow = me == null ? Set.of() : new HashSet<>(followingIds(me));
        List<UserBriefVO> out = new ArrayList<>();
        for (Long id : ids) {
            User u = users.get(id);
            if (u == null) {
                continue;
            }
            UserBriefVO v = new UserBriefVO();
            v.setId(u.getId());
            v.setNickname(u.getNickname());
            v.setAvatar(u.getAvatar());
            v.setBio(u.getBio());
            v.setFollowed(mineFollow.contains(id));
            out.add(v);
        }
        return out;
    }

    public List<PostVO> toVOs(List<Post> posts, Long me) {
        if (posts.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, User> users = userMap(posts.stream().map(Post::getUserId).collect(Collectors.toSet()));
        Set<Long> liked = me == null ? Set.of() : likeMapper.selectList(new LambdaQueryWrapper<PostLike>()
                        .eq(PostLike::getUserId, me).in(PostLike::getPostId, posts.stream().map(Post::getId).collect(Collectors.toList())))
                .stream().map(PostLike::getPostId).collect(Collectors.toSet());
        Set<Long> following = me == null ? Set.of() : new HashSet<>(followingIds(me));
        List<PostVO> out = new ArrayList<>();
        for (Post p : posts) {
            PostVO v = new PostVO();
            v.setId(p.getId());
            v.setUserId(p.getUserId());
            User u = users.get(p.getUserId());
            v.setNickname(u == null ? null : u.getNickname());
            v.setAvatar(u == null ? null : u.getAvatar());
            v.setContent(p.getContent());
            List<String> imgs = p.getImagesJson() == null ? new ArrayList<>() : JSONUtil.toList(p.getImagesJson(), String.class);
            v.setImages(imgs);
            v.setCover(imgs.isEmpty() ? null : imgs.get(0));
            v.setCity(p.getCity());
            v.setTopic(p.getTopic());
            v.setLikeCount(p.getLikeCount());
            v.setCommentCount(p.getCommentCount());
            v.setLiked(liked.contains(p.getId()));
            v.setFollowed(following.contains(p.getUserId()));
            v.setCreateTime(p.getCreateTime());
            out.add(v);
        }
        return out;
    }
}