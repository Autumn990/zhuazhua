package com.zhuazhua;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.ApplicationTimeline;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.entity.PetFavorite;
import com.zhuazhua.module.pet.mapper.AdoptionApplicationMapper;
import com.zhuazhua.module.pet.mapper.ApplicationTimelineMapper;
import com.zhuazhua.module.pet.mapper.PetFavoriteMapper;
import com.zhuazhua.module.pet.mapper.PetMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@org.springframework.test.context.TestPropertySource(properties = {"zhuazhua.sms.mock-code=123456", "zhuazhua.auth.allow-legacy-default-password=true", "spring.rabbitmq.listener.simple.auto-startup=false"})
@AutoConfigureMockMvc
class AuditFixesTests {
    @Autowired MockMvc mvc;
    @Autowired StringRedisTemplate redis;
    @Autowired PetFavoriteMapper favMapper;
    @Autowired AdoptionApplicationMapper appMapper;
    @Autowired ApplicationTimelineMapper timelineMapper;
    @Autowired PetMapper petMapper;

    private JSONObject call(MockHttpServletRequestBuilder rb, String token, Object json) throws Exception {
        if (token != null) rb.header("Authorization", token);
        if (json != null) rb.contentType(MediaType.APPLICATION_JSON).content(JSONUtil.toJsonStr(json));
        return JSONUtil.parseObj(mvc.perform(rb).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private String login(String phone) throws Exception {
        redis.delete("login:code:cd:" + phone);
        redis.delete("login:code:day:" + java.time.LocalDate.now() + ":" + phone);
        call(post("/api/auth/code").param("phone", phone), null, null);
        return call(post("/api/auth/login"), null, Map.of("phone", phone, "code", "123456")).getJSONObject("data").getStr("token");
    }

    @Test
    void smsRateLimit_and_phoneMasking() throws Exception {
        String p = "13911112222";
        redis.delete("login:code:cd:" + p);
        redis.delete("login:code:day:" + java.time.LocalDate.now() + ":" + p);
        assertEquals(200, call(post("/api/auth/code").param("phone", p), null, null).getInt("code"));
        assertEquals(400, call(post("/api/auth/code").param("phone", p), null, null).getInt("code"), "60秒冷却期内拒绝重发");

        String u3 = login("13800000003");
        JSONObject me = call(get("/api/user/me"), u3, null).getJSONObject("data");
        assertEquals("138****0003", me.getStr("phone"), "手机号应脱敏");
        redis.delete("login:code:cd:" + p);
    }

    @Test
    void validation_notice_pet_product_and_monitor() throws Exception {
        String a1 = login("13800000001");
        assertEquals(400, call(post("/admin/notice/publish"), a1, Map.of("content", "   ")).getInt("code"));
        assertEquals(400, call(post("/admin/pets"), a1, Map.of("name", "", "species", "猫")).getInt("code"));
        assertEquals(400, call(post("/admin/products"), a1, Map.of("name", "负价商品", "category", "其他", "price", -5)).getInt("code"));
        JSONObject mon = call(get("/admin/activities/1/monitor"), a1, null);
        assertEquals(200, mon.getInt("code"));
        assertNotNull(mon.getJSONObject("data").getInt("dbStock"));
    }

    @Test
    void favorite_cancelAdoption_and_deletePost() throws Exception {
        String u3 = login("13800000003"), u4 = login("13800000004");
        try {
            assertTrue(call(post("/api/pets/1/favorite"), u3, null).getJSONObject("data").getBool("favorited"));
            assertTrue(call(get("/api/pets/favorites"), u3, null).getJSONArray("data").size() >= 1);
            assertFalse(call(post("/api/pets/1/favorite"), u3, null).getJSONObject("data").getBool("favorited"));

            // 提交领养并主动撤回
            String f = "{\"petId\":5,\"realName\":\"测试\",\"phone\":\"13900000099\",\"city\":\"上海\",\"housing\":\"自有住房\",\"hasExperience\":1,\"familyAgree\":1,\"reason\":\"撤回测试\"}";
            Long appId = call(post("/api/adoptions"), u3, JSONUtil.parseObj(f)).getJSONObject("data").getLong("id");
            assertEquals(1, petMapper.selectById(5L).getStatus());
            assertEquals(404, call(post("/api/adoptions/" + appId + "/cancel"), u4, null).getInt("code"), "他人不可撤回");
            assertEquals(200, call(post("/api/adoptions/" + appId + "/cancel"), u3, null).getInt("code"));
            assertEquals(0, petMapper.selectById(5L).getStatus(), "撤回后宠物回到待领养");

            // 发布并删除自己的动态（他人不可删）
            Long pid = call(post("/api/posts"), u3, Map.of("content", "将被删除的动态")).getJSONObject("data").getLong("id");
            assertEquals(404, call(delete("/api/posts/" + pid), u4, null).getInt("code"));
            assertEquals(200, call(delete("/api/posts/" + pid), u3, null).getInt("code"));
            assertEquals(404, call(get("/api/posts/" + pid), null, null).getInt("code"));
        } finally {
            favMapper.delete(new LambdaQueryWrapper<PetFavorite>().eq(PetFavorite::getUserId, 3L));
            appMapper.selectList(new LambdaQueryWrapper<AdoptionApplication>().eq(AdoptionApplication::getPhone, "13900000099")).forEach(a ->
                    timelineMapper.delete(new LambdaQueryWrapper<ApplicationTimeline>().eq(ApplicationTimeline::getApplicationId, a.getId())));
            appMapper.delete(new LambdaQueryWrapper<AdoptionApplication>().eq(AdoptionApplication::getPhone, "13900000099"));
            Pet p = new Pet(); p.setId(5L); p.setStatus(0); petMapper.updateById(p);
        }
    }
}
