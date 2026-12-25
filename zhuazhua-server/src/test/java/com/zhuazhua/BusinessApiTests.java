package com.zhuazhua;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.module.community.entity.Post;
import com.zhuazhua.module.community.mapper.*;
import com.zhuazhua.module.mall.entity.MallOrder;
import com.zhuazhua.module.mall.mapper.MallOrderMapper;
import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.mapper.*;
import com.zhuazhua.module.user.entity.Message;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {"zhuazhua.sms.cooldown-seconds=0", "zhuazhua.sms.mock-code=123456", "zhuazhua.auth.allow-legacy-default-password=true", "spring.rabbitmq.listener.simple.auto-startup=false"})
class BusinessApiTests {
    @Autowired MockMvc mvc;
    @Autowired PetMapper petMapper;
    @Autowired AdoptionApplicationMapper appMapper;
    @Autowired ApplicationTimelineMapper timelineMapper;
    @Autowired MessageMapper messageMapper;
    @Autowired UserMapper userMapper;
    @Autowired SignInMapper signMapper;
    @Autowired PostMapper postMapper;
    @Autowired PostLikeMapper likeMapper;
    @Autowired PostCommentMapper commentMapper;
    @Autowired PostReportMapper reportMapper;
    @Autowired FollowMapper followMapper;
    @Autowired MallOrderMapper orderMapper;
    @Autowired com.zhuazhua.module.mall.mapper.FlashActivityMapper activityMapper;
    @Autowired org.springframework.data.redis.core.StringRedisTemplate redisTpl;

    String login(String phone) throws Exception {
        mvc.perform(post("/api/auth/code").param("phone", phone));
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"" + phone + "\",\"code\":\"123456\"}")).andReturn().getResponse().getContentAsString();
        return JSONUtil.parseObj(body).getJSONObject("data").getStr("token");
    }

    JSONObject call(MockHttpServletRequestBuilder rb, String token, Object json) throws Exception {
        rb.header("Authorization", token == null ? "" : token);
        if (json != null) {
            rb.contentType(MediaType.APPLICATION_JSON).content(JSONUtil.toJsonStr(json));
        }
        return JSONUtil.parseObj(mvc.perform(rb).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    static final String FORM = "{\"petId\":%d,\"realName\":\"测试\",\"phone\":\"13900000000\",\"city\":\"上海\",\"housing\":\"自有住房\",\"hasExperience\":1,\"familyAgree\":1,\"reason\":\"我会好好照顾它\"}";

    @Test
    void adoptionFlow_submit_approve_reject_and_isolation() throws Exception {
        String u3 = login("13800000003"), u4 = login("13800000004"), a1 = login("13800000001"), a2 = login("13800000002");
        // 多维筛选
        JSONObject list = call(get("/api/pets").param("species", "猫").param("gender", "2"), null, null);
        assertEquals(200, list.getInt("code"));
        assertEquals(2, list.getJSONObject("data").getInt("total")); // 奶糖、芝麻
        try {
            // 通过流程：奶糖(2)
            JSONObject r = call(post("/api/adoptions"), u3, JSONUtil.parseObj(String.format(FORM, 2)));
            assertEquals(200, r.getInt("code"), r.toString());
            Long appId = r.getJSONObject("data").getLong("id");
            assertEquals(1, petMapper.selectById(2L).getStatus(), "提交后宠物=审核中");
            // 另一用户同时申请同一宠物 -> 冲突
            assertEquals(409, call(post("/api/adoptions"), u4, JSONUtil.parseObj(String.format(FORM, 2))).getInt("code"));
            // 后台 2 号站无权审核
            assertEquals(404, call(post("/admin/adoptions/" + appId + "/approve"), a2, null).getInt("code"));
            assertEquals(1, petMapper.selectById(2L).getStatus());
            // 1 号站审核通过
            assertEquals(200, call(post("/admin/adoptions/" + appId + "/approve"), a1, null).getInt("code"));
            assertEquals(2, petMapper.selectById(2L).getStatus(), "通过后宠物=已领养");
            assertEquals(409, call(post("/admin/adoptions/" + appId + "/approve"), a1, null).getInt("code"), "重复审核冲突");
            JSONObject detail = call(get("/api/adoptions/" + appId), u3, null).getJSONObject("data");
            assertTrue(detail.getJSONArray("timeline").size() >= 3);
            assertEquals(404, call(get("/api/adoptions/" + appId), u4, null).getInt("code"), "他人不可查看");
            // 缓存已被主动删除，详情反映新状态
            assertEquals(2, call(get("/api/pets/2"), null, null).getJSONObject("data").getInt("status"));

            // 驳回流程：豆包(3)
            r = call(post("/api/adoptions"), u4, JSONUtil.parseObj(String.format(FORM, 3)));
            Long appId2 = r.getJSONObject("data").getLong("id");
            assertEquals(400, call(post("/admin/adoptions/" + appId2 + "/reject"), a1, java.util.Map.of("reason", "")).getInt("code"));
            assertEquals(200, call(post("/admin/adoptions/" + appId2 + "/reject"), a1, java.util.Map.of("reason", "居住条件不符")).getInt("code"));
            assertEquals(0, petMapper.selectById(3L).getStatus(), "驳回后宠物回到待领养");
            JSONObject pg = call(get("/admin/adoptions").param("status", "2"), a1, null);
            assertTrue(pg.getJSONObject("data").getInt("total") >= 1);
            // 2 号站看不到 1 号站申请
            assertEquals(0, call(get("/admin/adoptions"), a2, null).getJSONObject("data").getInt("total"));
        } finally {
            appMapper.selectList(new LambdaQueryWrapper<AdoptionApplication>().eq(AdoptionApplication::getPhone, "13900000000")).forEach(a ->
                    timelineMapper.delete(new LambdaQueryWrapper<com.zhuazhua.module.pet.entity.ApplicationTimeline>().eq(com.zhuazhua.module.pet.entity.ApplicationTimeline::getApplicationId, a.getId())));
            appMapper.delete(new LambdaQueryWrapper<AdoptionApplication>().eq(AdoptionApplication::getPhone, "13900000000"));
            messageMapper.delete(new LambdaQueryWrapper<Message>().eq(Message::getType, "ADOPTION"));
            for (long id : new long[]{2, 3}) {
                Pet p = new Pet();
                p.setId(id);
                p.setStatus(0);
                petMapper.updateById(p);
            }
        }
    }

    @Test
    void communityFlow_post_like_comment_follow_report_governance() throws Exception {
        String u3 = login("13800000003"), u4 = login("13800000004"), a1 = login("13800000001"), a2 = login("13800000002");
        Long postId = null;
        try {
            JSONObject r = call(post("/api/posts"), u3, java.util.Map.of("content", "测试动态：今天天气真好", "city", "上海"));
            assertEquals(200, r.getInt("code"), r.toString());
            postId = r.getJSONObject("data").getLong("id");
            assertEquals(400, call(post("/api/posts"), u3, java.util.Map.of("content", "")).getInt("code"));
            // 点赞切换
            assertTrue(call(post("/api/posts/" + postId + "/like"), u4, null).getJSONObject("data").getBool("liked"));
            JSONObject unl = call(post("/api/posts/" + postId + "/like"), u4, null).getJSONObject("data");
            assertFalse(unl.getBool("liked"));
            assertEquals(0, unl.getInt("likeCount"));
            call(post("/api/posts/" + postId + "/like"), u4, null);
            // 评论
            assertEquals(200, call(post("/api/posts/" + postId + "/comments"), u4, java.util.Map.of("content", "赞！")).getInt("code"));
            JSONObject d = call(get("/api/posts/" + postId), u4, null).getJSONObject("data");
            assertEquals(1, d.getInt("likeCount"));
            assertEquals(1, d.getInt("commentCount"));
            assertTrue(d.getBool("liked"));
            assertEquals(1, call(get("/api/posts/" + postId + "/comments"), null, null).getJSONObject("data").getInt("total"));
            // 关注流：u4 关注 u3 后，follow tab 出现该动态
            assertEquals(0, call(get("/api/posts").param("tab", "follow"), u4, null).getJSONObject("data").getJSONArray("list")
                    .stream().filter(o -> ((JSONObject) o).getLong("userId") == 3L).count() > 0 ? 1 : 0);
            assertEquals(200, call(post("/api/follow/3"), u4, null).getInt("code"));
            long cnt = call(get("/api/posts").param("tab", "follow"), u4, null).getJSONObject("data").getJSONArray("list")
                    .stream().filter(o -> ((JSONObject) o).getLong("userId") == 3L).count();
            assertTrue(cnt >= 1);
            assertEquals(400, call(post("/api/follow/4"), u4, null).getInt("code"), "不能关注自己");
            // 共同关注：3 与 4 都关注 5
            assertEquals(1, call(get("/api/follow/common/4"), u3, null).getJSONArray("data").size());
            assertEquals(3, call(get("/api/users/3/home"), u4, null).getJSONObject("data").getInt("followingCount") + 1);
            // 举报 -> 后台治理（默认归属 1 号站）
            assertEquals(200, call(post("/api/posts/" + postId + "/report"), u4, java.util.Map.of("reason", "测试违规")).getInt("code"));
            assertEquals(409, call(post("/api/posts/" + postId + "/report"), u4, java.util.Map.of("reason", "重复")).getInt("code"));
            Long reportId = reportMapper.selectList(new LambdaQueryWrapper<com.zhuazhua.module.community.entity.PostReport>()
                    .eq(com.zhuazhua.module.community.entity.PostReport::getPostId, postId)).get(0).getId();
            assertEquals(404, call(post("/admin/reports/" + reportId + "/handle"), a2, java.util.Map.of("action", "takedown")).getInt("code"));
            assertEquals(200, call(post("/admin/reports/" + reportId + "/handle"), a1, java.util.Map.of("action", "takedown", "remark", "违规")).getInt("code"));
            assertEquals(0, postMapper.selectById(postId).getStatus());
            assertEquals(404, call(get("/api/posts/" + postId), null, null).getInt("code"));
        } finally {
            if (postId != null) {
                reportMapper.delete(new LambdaQueryWrapper<com.zhuazhua.module.community.entity.PostReport>().eq(com.zhuazhua.module.community.entity.PostReport::getPostId, postId));
                commentMapper.delete(new LambdaQueryWrapper<com.zhuazhua.module.community.entity.PostComment>().eq(com.zhuazhua.module.community.entity.PostComment::getPostId, postId));
                likeMapper.delete(new LambdaQueryWrapper<com.zhuazhua.module.community.entity.PostLike>().eq(com.zhuazhua.module.community.entity.PostLike::getPostId, postId));
                postMapper.deleteById(postId);
            }
            followMapper.delete(new LambdaQueryWrapper<com.zhuazhua.module.community.entity.Follow>().eq(com.zhuazhua.module.community.entity.Follow::getUserId, 4L).eq(com.zhuazhua.module.community.entity.Follow::getFollowUserId, 3L));
            messageMapper.delete(new LambdaQueryWrapper<Message>().in(Message::getType, "INTERACT", "SYSTEM").gt(Message::getId, 2));
        }
    }

    @Test
    void sign_once_per_day_and_profile_update() throws Exception {
        String u5 = login("13800000005");
        int before = userMapper.selectById(5L).getPoints();
        try {
            JSONObject s = call(post("/api/user/sign"), u5, null);
            assertEquals(200, s.getInt("code"), s.toString());
            assertTrue(s.getJSONObject("data").getBool("signedToday"));
            assertEquals(400, call(post("/api/user/sign"), u5, null).getInt("code"), "重复签到");
            assertTrue(userMapper.selectById(5L).getPoints() > before);
            assertEquals(1, call(get("/api/user/sign/info"), u5, null).getJSONObject("data").getJSONArray("monthSignedDays").size());
            JSONObject up = call(put("/api/user/me"), u5, java.util.Map.of("nickname", "小米粒2", "city", "北京"));
            assertEquals("小米粒2", up.getJSONObject("data").getStr("nickname"));
            assertEquals(400, call(put("/api/user/me"), u5, java.util.Map.of("nickname", "这个昵称实在是太长太长太长太长太长太长太长了")).getInt("code"));
            call(put("/api/user/me"), u5, java.util.Map.of("nickname", "小米粒"));
            // 消息中心
            assertTrue(call(get("/api/messages/unread-count"), u5, null).getJSONObject("data").getInt("count") >= 0);
        } finally {
            signMapper.delete(new LambdaQueryWrapper<com.zhuazhua.module.user.entity.SignIn>().eq(com.zhuazhua.module.user.entity.SignIn::getUserId, 5L));
            User u = new User();
            u.setId(5L);
            u.setPoints(before);
            userMapper.updateById(u);
        }
    }

    @Test
    void orderShipAndConfirm_withIsolation() throws Exception {
        String u3 = login("13800000003"), a1 = login("13800000001"), a2 = login("13800000002");
        MallOrder o = new MallOrder();
        o.setOrderNo(777000111L);
        o.setActivityId(1L);
        o.setProductId(1L);
        o.setShelterId(1L);
        o.setUserId(3L);
        o.setAmount(java.math.BigDecimal.ZERO);
        o.setStatus(MallOrder.PENDING_SHIP);
        orderMapper.insert(o);
        try {
            assertEquals(1, call(get("/admin/orders"), a1, null).getJSONObject("data").getInt("total"));
            assertEquals(0, call(get("/admin/orders"), a2, null).getJSONObject("data").getInt("total"));
            assertEquals(404, call(post("/admin/orders/" + o.getId() + "/ship"), a2, java.util.Map.of("company", "顺丰", "logisticsNo", "SF1")).getInt("code"));
            assertEquals(400, call(post("/admin/orders/" + o.getId() + "/ship"), a1, java.util.Map.of("company", "顺丰")).getInt("code"));
            assertEquals(200, call(post("/admin/orders/" + o.getId() + "/ship"), a1, java.util.Map.of("company", "顺丰", "logisticsNo", "SF123")).getInt("code"));
            assertEquals(409, call(post("/admin/orders/" + o.getId() + "/ship"), a1, java.util.Map.of("company", "顺丰", "logisticsNo", "SF123")).getInt("code"));
            JSONObject st = call(get("/api/orders/777000111/status"), u3, null).getJSONObject("data");
            assertEquals("SHIPPED", st.getStr("status"));
            assertEquals("SF123", st.getStr("logisticsNo"));
            assertEquals(200, call(post("/api/orders/777000111/confirm"), u3, null).getInt("code"));
            assertEquals("DONE", call(get("/api/orders/777000111/status"), u3, null).getJSONObject("data").getStr("status"));
            assertEquals(1, call(get("/api/orders/mine").param("status", "3"), u3, null).getJSONObject("data").getInt("total"));
        } finally {
            orderMapper.deleteById(o.getId());
            messageMapper.delete(new LambdaQueryWrapper<Message>().eq(Message::getType, "ORDER"));
        }
    }

    @Test
    void adminActivityCrud_dashboard_stats_settings_and_openapi() throws Exception {
        String a1 = login("13800000001"), a2 = login("13800000002");
        // 活动管理：创建/校验/隔离
        java.util.Map<String, Object> form = new java.util.HashMap<>();
        form.put("title", "测试活动");
        form.put("productId", 1);
        form.put("totalStock", 5);
        form.put("startTime", "2030-01-01T10:00:00");
        form.put("endTime", "2030-01-02T10:00:00");
        JSONObject c = call(post("/admin/activities"), a1, form);
        assertEquals(200, c.getInt("code"), c.toString());
        Long id = c.getJSONObject("data").getLong("id");
        try {
            assertEquals(404, call(post("/admin/activities/" + id + "/warmup"), a2, null).getInt("code"), "他站不可预热");
            form.put("productId", 4); // 2 号站商品
            assertEquals(400, call(post("/admin/activities"), a1, form).getInt("code"), "不可使用他站商品");
            assertEquals(200, call(post("/admin/activities/" + id + "/warmup"), a1, null).getInt("code"));
            form.put("productId", 1);
            assertEquals(409, call(put("/admin/activities/" + id), a1, form).getInt("code"), "预热后不可编辑");
        } finally {
            activityMapper.deleteById(id);
            redisTpl.delete(java.util.Arrays.asList("flash:stock:" + id, "flash:users:" + id, "flash:info:" + id));
        }
        // 工作台/统计
        JSONObject dash = call(get("/admin/dashboard"), a1, null).getJSONObject("data");
        assertEquals(5, dash.getInt("totalPets"));
        assertEquals(0, call(get("/admin/dashboard"), a2, null).getJSONObject("data").getInt("pendingApplications"));
        assertEquals(30, call(get("/admin/stats/trend"), a1, null).getJSONArray("data").size());
        assertNotNull(call(get("/admin/stats/category"), a1, null).getJSONObject("data").getJSONArray("petSpecies"));
        // 救助站设置
        assertEquals("阳光流浪动物救助站", call(get("/admin/shelter"), a1, null).getJSONObject("data").getStr("name"));
        assertEquals("暖心宠物之家", call(get("/admin/shelter"), a2, null).getJSONObject("data").getStr("name"));
        // 首页聚合与 OpenAPI
        assertEquals(6, call(get("/api/home"), null, null).getJSONObject("data").getJSONArray("pets").size() > 0 ? 6 : 0);
        String api = mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
        assertTrue(api.contains("/api/pets") && api.contains("/admin/adoptions/{id}/approve"));
    }
}