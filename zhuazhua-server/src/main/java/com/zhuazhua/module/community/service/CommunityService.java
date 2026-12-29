package com.zhuazhua.module.community.service;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.CityUtils;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.community.dto.*;
import com.zhuazhua.module.community.entity.*;
import com.zhuazhua.module.community.mapper.*;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.MessageService;
import org.springframework.beans.factory.annotation.Autowired;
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
    @Autowired(required = false)
    private ShelterMapper shelterMapper;
    @Value("${zhuazhua.report.default-shelter-id:1}")
    private Long defaultReportShelterId = 1L;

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
            User meUser = me == null ? null : userMapper.selectById(me);
            String c = StringUtils.hasText(city) ? city : (meUser == null ? null : meUser.getCity());
            String norm = CityUtils.normalize(c);
            if (!StringUtils.hasText(norm)) {
                return new PageResult<>(0, new ArrayList<>());
            }
            w.in(Post::getCity, List.of(norm, norm + "市")).orderByDesc(Post::getCreateTime);
        } else {
            w.last("ORDER BY (like_count * 2 + comment_count) DESC, create_time DESC");
        }
        Page<Post> p = postMapper.selectPage(new Page<>(page, size), w);
        return new PageResult<>(p.getTotal(), toVOs(p.getRecords(), me));
    }

    /** 搜索正常状态动态。 */
    public List<PostVO> searchPosts(String keyword, Long me, int limit) {
        if (!StringUtils.hasText(keyword)) {
            return new ArrayList<>();
        }
        Page<Post> p = postMapper.selectPage(new Page<>(1, Math.min(Math.max(limit, 1), 20)),
                new LambdaQueryWrapper<Post>()
                        .eq(Post::getStatus, 1)
                        .and(w -> w.like(Post::getContent, keyword.trim()).or().like(Post::getTopic, keyword.trim()))
                        .orderByDesc(Post::getCreateTime));
        return toVOs(p.getRecords(), me);
    }

    public PageResult<PostVO> userPosts(Long uid, Long me, int page, int size) {
        Page<Post> p = postMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Post>()
                .eq(Post::getUserId, uid).eq(Post::getStatus, 1).orderByDesc(Post::getCreateTime));
        return new PageResult<>(p.getTotal(), toVOs(p.getRecords(), me));
    }

    public PostVO detail(Long id, Long me) {
        Post p = postMapper.selectById(id);
        if (p == null || p.getStatus() == null || p.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已被删除");
        }
        return toVOs(List.of(p), me).get(0);
    }

    public Long publish(Long uid, PostForm f) {
        List<String> images = new ArrayList<>();
        if (f.getImages() != null) {
            for (String img : f.getImages()) {
                if (!StringUtils.hasText(img)) continue;
                String trimmed = img.trim();
                if (trimmed.length() > 200 || (!trimmed.startsWith("/files/") && !trimmed.startsWith("/static/"))) {
                    throw new BizException(ErrorCode.BAD_REQUEST, "图片地址非法，请通过上传接口上传");
                }
                if (!images.contains(trimmed)) {
                    images.add(trimmed);
                }
            }
        }
        if (StringUtils.hasText(f.getCover())) {
            String cover = f.getCover().trim();
            if (cover.length() > 200 || (!cover.startsWith("/files/") && !cover.startsWith("/static/"))) {
                throw new BizException(ErrorCode.BAD_REQUEST, "封面地址非法");
            }
            if (images.remove(cover)) {
                images.add(0, cover);
            }
        }
        User author = userMapper.selectById(uid);
        String rawCity = StringUtils.hasText(f.getCity()) ? f.getCity() : (author == null ? null : author.getCity());
        String normCity = CityUtils.normalize(rawCity);
        Post p = new Post();
        p.setUserId(uid);
        p.setContent(f.getContent());
        p.setImagesJson(images.isEmpty() ? null : JSONUtil.toJsonStr(images));
        p.setCity(normCity.isEmpty() ? null : normCity);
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

    /** 仅评论作者本人可删除自己的评论（软删除，并 BFS 级联软删全部后代子回复且按实际行数扣减评论数）。 */
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long uid, Long postId, Long commentId) {
        int n = commentMapper.update(null, new LambdaUpdateWrapper<PostComment>()
                .eq(PostComment::getId, commentId).eq(PostComment::getPostId, postId)
                .eq(PostComment::getUserId, uid).eq(PostComment::getStatus, 1)
                .set(PostComment::getStatus, 0));
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "评论不存在或无权删除");
        }
        Set<Long> descendantIds = new LinkedHashSet<>();
        Queue<Long> queue = new ArrayDeque<>();
        queue.add(commentId);
        while (!queue.isEmpty()) {
            List<Long> parents = new ArrayList<>(queue);
            queue.clear();
            List<PostComment> children = commentMapper.selectList(new LambdaQueryWrapper<PostComment>()
                    .select(PostComment::getId)
                    .eq(PostComment::getPostId, postId)
                    .eq(PostComment::getStatus, 1)
                    .in(PostComment::getParentId, parents));
            if (children == null || children.isEmpty()) {
                break;
            }
            for (PostComment ch : children) {
                if (ch.getId() != null && descendantIds.add(ch.getId())) {
                    queue.add(ch.getId());
                }
            }
        }
        int childRemoved = 0;
        if (!descendantIds.isEmpty()) {
            childRemoved = commentMapper.update(null, new LambdaUpdateWrapper<PostComment>()
                    .eq(PostComment::getPostId, postId)
                    .eq(PostComment::getStatus, 1)
                    .in(PostComment::getId, descendantIds)
                    .set(PostComment::getStatus, 0));
        }
        changeCount(postId, "comment_count", -(n + childRemoved));
    }

    /** 点赞/取消点赞(切换)。(post_id,user_id) 唯一键保证并发不重复计数。 */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> toggleLike(Long uid, Long postId) {
        Post post = postMapper.selectOne(new LambdaQueryWrapper<Post>()
                .eq(Post::getId, postId).last("FOR UPDATE"));
        if (post == null || post.getStatus() == null || post.getStatus() != 1) {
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
                    String nick = safeNickname(uid);
                    messageService.send(post.getUserId(), "INTERACT", "有人赞了你的动态", nick + " 赞了你的动态", postId);
                }
            } catch (DuplicateKeyException ignore) {
            }
            liked = true;
        }
        Post latest = postMapper.selectById(postId);
        int count = latest == null || latest.getLikeCount() == null ? 0 : latest.getLikeCount();
        return Map.of("liked", liked, "likeCount", count);
    }

    private void changeCount(Long postId, String col, int delta) {
        postMapper.update(null, new LambdaUpdateWrapper<Post>().eq(Post::getId, postId)
                .setSql(col + " = GREATEST(" + col + " + (" + delta + "), 0)"));
    }

    private String safeNickname(Long uid) {
        User u = userMapper.selectById(uid);
        return (u == null || !StringUtils.hasText(u.getNickname())) ? "爪友" : u.getNickname();
    }

    // ---------------- 评论 ----------------

    public PageResult<CommentVO> comments(Long postId, int page, int size) {
        Post post = postMapper.selectById(postId);
        if (post == null || post.getStatus() == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已被删除");
        }
        Page<PostComment> p = commentMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<PostComment>()
                .eq(PostComment::getPostId, postId).eq(PostComment::getStatus, 1).orderByDesc(PostComment::getCreateTime));
        List<PostComment> records = p.getRecords();
        Set<Long> parentIds = records.stream()
                .map(PostComment::getParentId)
                .filter(pid -> pid != null && pid > 0L)
                .collect(Collectors.toSet());
        Map<Long, PostComment> parentMap = parentIds.isEmpty() ? Collections.emptyMap()
                : commentMapper.selectBatchIds(parentIds).stream()
                .collect(Collectors.toMap(PostComment::getId, x -> x, (a, b) -> a));
        Set<Long> userIds = new HashSet<>();
        records.stream().map(PostComment::getUserId).filter(Objects::nonNull).forEach(userIds::add);
        parentMap.values().stream().map(PostComment::getUserId).filter(Objects::nonNull).forEach(userIds::add);
        Map<Long, User> users = userMap(userIds);
        List<CommentVO> list = new ArrayList<>();
        for (PostComment c : records) {
            CommentVO v = new CommentVO();
            v.setId(c.getId());
            v.setUserId(c.getUserId());
            User u = users.get(c.getUserId());
            v.setNickname(u == null ? null : u.getNickname());
            v.setAvatar(u == null ? null : u.getAvatar());
            v.setParentId(c.getParentId());
            if (c.getParentId() != null && c.getParentId() > 0L) {
                PostComment parent = parentMap.get(c.getParentId());
                if (parent != null) {
                    User pu = users.get(parent.getUserId());
                    v.setReplyToNickname(pu == null ? "爪友" : pu.getNickname());
                }
            }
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
        if (post == null || post.getStatus() == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在");
        }
        PostComment parent = null;
        if (parentId != null && parentId != 0L) {
            parent = commentMapper.selectById(parentId);
            if (parent == null || !postId.equals(parent.getPostId()) || !Integer.valueOf(1).equals(parent.getStatus())) {
                throw new BizException(ErrorCode.NOT_FOUND, "父评论不存在或不属于该动态");
            }
        }
        PostComment c = new PostComment();
        c.setPostId(postId);
        c.setUserId(uid);
        c.setParentId(parentId == null ? 0L : parentId);
        c.setContent(content);
        c.setStatus(1);
        commentMapper.insert(c);
        changeCount(postId, "comment_count", 1);
        String preview = content.length() > 200 ? content.substring(0, 200) + "…" : content;
        String senderNick = safeNickname(uid);
        if (!post.getUserId().equals(uid)) {
            messageService.send(post.getUserId(), "INTERACT", "有人评论了你的动态", senderNick + "：" + preview, postId);
        }
        if (parent != null && parent.getUserId() != null
                && !parent.getUserId().equals(uid)
                && !parent.getUserId().equals(post.getUserId())) {
            messageService.send(parent.getUserId(), "INTERACT", "有人回复了你的评论", senderNick + "：" + preview, postId);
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
            messageService.send(target, "INTERACT", "你有新的粉丝", safeNickname(me) + " 关注了你", me);
        } catch (DuplicateKeyException ignore) {
        }
    }

    public void unfollow(Long me, Long target) {
        followMapper.delete(new LambdaQueryWrapper<Follow>().eq(Follow::getUserId, me).eq(Follow::getFollowUserId, target));
    }

    private List<Long> followingIds(Long uid) {
        return followMapper.selectList(new LambdaQueryWrapper<Follow>()
                        .select(Follow::getFollowUserId)
                        .eq(Follow::getUserId, uid))
                .stream().map(Follow::getFollowUserId).collect(Collectors.toList());
    }

    /** 仅查询指定目标集合中的关注关系，避免每次渲染全量拉取用户关注列表。 */
    private Set<Long> followedSubset(Long me, Collection<Long> targetIds) {
        if (me == null || targetIds == null || targetIds.isEmpty()) {
            return Set.of();
        }
        return followMapper.selectList(new LambdaQueryWrapper<Follow>()
                        .select(Follow::getFollowUserId)
                        .eq(Follow::getUserId, me)
                        .in(Follow::getFollowUserId, targetIds))
                .stream().map(Follow::getFollowUserId).collect(Collectors.toSet());
    }

    public PageResult<UserBriefVO> followList(Long uid, boolean followers, Long me, int page, int size) {
        Page<Follow> p = followMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Follow>()
                .eq(followers ? Follow::getFollowUserId : Follow::getUserId, uid).orderByDesc(Follow::getId));
        List<Long> ids = p.getRecords().stream().map(f -> followers ? f.getUserId() : f.getFollowUserId()).collect(Collectors.toList());
        return new PageResult<>(p.getTotal(), briefs(ids, me));
    }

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

    /** 举报动态：仅正常状态动态可举报；事务内加行锁防并发重复举报，优先路由至同城救助站。 */
    @Transactional(rollbackFor = Exception.class)
    public void report(Long uid, Long postId, String reason) {
        if (!StringUtils.hasText(reason)) {
            throw new BizException("请填写举报原因");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 200) {
            throw new BizException("举报原因最多 200 字");
        }
        Post post = postMapper.selectOne(new LambdaQueryWrapper<Post>()
                .eq(Post::getId, postId).last("FOR UPDATE"));
        if (post == null || post.getStatus() == null || post.getStatus() != 1) {
            throw new BizException(ErrorCode.NOT_FOUND, "动态不存在或已下架");
        }
        Long dup = reportMapper.selectCount(new LambdaQueryWrapper<PostReport>()
                .eq(PostReport::getPostId, postId).eq(PostReport::getReporterId, uid).eq(PostReport::getStatus, 0));
        if (dup != null && dup > 0) {
            throw new BizException(ErrorCode.CONFLICT, "您已举报过该动态，请等待处理");
        }
        PostReport r = new PostReport();
        r.setPostId(postId);
        r.setReporterId(uid);
        r.setShelterId(resolveReportShelterId(post.getCity()));
        r.setReason(trimmed);
        r.setStatus(0);
        reportMapper.insert(r);
    }

    private Long resolveReportShelterId(String city) {
        String norm = CityUtils.normalize(city);
        if (shelterMapper != null && StringUtils.hasText(norm)) {
            List<Shelter> shelters = shelterMapper.selectList(new LambdaQueryWrapper<Shelter>().orderByAsc(Shelter::getId));
            for (Shelter sh : shelters) {
                if (norm.equals(CityUtils.cityOfAddress(sh.getAddress()))) {
                    return sh.getId();
                }
            }
        }
        return defaultReportShelterId;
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
        Set<Long> mineFollow = followedSubset(me, ids);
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
        Set<Long> authorIds = posts.stream().map(Post::getUserId).collect(Collectors.toSet());
        Map<Long, User> users = userMap(authorIds);
        Set<Long> liked = me == null ? Set.of() : likeMapper.selectList(new LambdaQueryWrapper<PostLike>()
                        .eq(PostLike::getUserId, me).in(PostLike::getPostId, posts.stream().map(Post::getId).collect(Collectors.toList())))
                .stream().map(PostLike::getPostId).collect(Collectors.toSet());
        Set<Long> following = followedSubset(me, authorIds);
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
