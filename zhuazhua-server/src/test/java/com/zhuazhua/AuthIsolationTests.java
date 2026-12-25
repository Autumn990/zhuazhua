package com.zhuazhua;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {"zhuazhua.sms.cooldown-seconds=0", "zhuazhua.sms.mock-code=123456", "zhuazhua.auth.allow-legacy-default-password=true", "spring.rabbitmq.listener.simple.auto-startup=false"})
class AuthIsolationTests {
    @Autowired
    MockMvc mvc;
    @Autowired
    StringRedisTemplate redis;

    private String login(String phone) throws Exception {
        mvc.perform(post("/api/auth/code").param("phone", phone)).andExpect(status().isOk());
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"code\":\"123456\"}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JSONObject data = JSONUtil.parseObj(body).getJSONObject("data");
        return data.getStr("token");
    }

    @Test
    void noTokenIs401() throws Exception {
        mvc.perform(get("/api/user/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/pets")).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongCodeRejected() throws Exception {
        mvc.perform(post("/api/auth/code").param("phone", "13800000003"));
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"phone\":\"13800000003\",\"code\":\"000000\"}")).andReturn().getResponse().getContentAsString();
        assertEquals(400, JSONUtil.parseObj(body).getInt("code"));
    }

    @Test
    void sessionStoredAsHashAndRenewed() throws Exception {
        String token = login("13800000003");
        String key = "login:token:" + token;
        assertEquals("USER", redis.opsForHash().get(key, "role"));
        redis.expire(key, java.time.Duration.ofSeconds(30));
        mvc.perform(get("/api/user/me").header("Authorization", token)).andExpect(status().isOk());
        Long ttl = redis.getExpire(key);
        assertTrue(ttl != null && ttl > 1000, "TTL should be renewed to ~30min, was " + ttl);
    }

    @Test
    void normalUserForbiddenOnAdmin() throws Exception {
        String token = login("13800000003");
        mvc.perform(get("/admin/pets").header("Authorization", token)).andExpect(status().isForbidden());
    }

    @Test
    void adminSeesOnlyOwnShelterData() throws Exception {
        String t1 = login("13800000001");
        String body = mvc.perform(get("/admin/pets").header("Authorization", t1))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        var list = JSONUtil.parseObj(body).getJSONArray("data");
        assertEquals(5, list.size());
        list.forEach(o -> assertEquals(1L, ((JSONObject) o).getLong("shelterId")));
        // 越权访问 2 号站宠物(id=6) -> 404
        String cross = mvc.perform(get("/admin/pets/6").header("Authorization", t1))
                .andReturn().getResponse().getContentAsString();
        assertEquals(404, JSONUtil.parseObj(cross).getInt("code"));
        // 2 号站管理员可访问自己的宠物
        String t2 = login("13800000002");
        String own = mvc.perform(get("/admin/pets/6").header("Authorization", t2))
                .andReturn().getResponse().getContentAsString();
        assertEquals(200, JSONUtil.parseObj(own).getInt("code"));
    }
}