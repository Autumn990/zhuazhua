package com.zhuazhua;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.module.pet.entity.PetSubmission;
import com.zhuazhua.module.pet.mapper.PetSubmissionMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest
@org.springframework.transaction.annotation.Transactional
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = {"zhuazhua.sms.cooldown-seconds=0", "zhuazhua.sms.mock-code=123456", "zhuazhua.auth.allow-legacy-default-password=true", "spring.rabbitmq.listener.simple.auto-startup=false"})
class PetSubmissionTenantTests {
    @Autowired MockMvc mvc;
    @Autowired PetSubmissionMapper submissionMapper;

    private String login(String phone) throws Exception {
        mvc.perform(post("/api/auth/code").param("phone", phone));
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"code\":\"123456\"}"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JSONUtil.parseObj(body).getJSONObject("data").getStr("token");
    }

    private JSONObject call(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request, String token, Object body) throws Exception {
        request.header("Authorization", token);
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(JSONUtil.toJsonStr(body));
        return JSONUtil.parseObj(mvc.perform(request).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    void submissionsAndReviewActionsStayWithinShelter() throws Exception {
        String user = login("13800000003");
        String adminOne = login("13800000001");
        String adminTwo = login("13800000002");
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Long firstId = null;
        Long secondId = null;
        try {
            firstId = call(post("/api/pet-submissions"), user, form("TenantA" + suffix, 1)).getLong("data");
            secondId = call(post("/api/pet-submissions"), user, form("TenantB" + suffix, 2)).getLong("data");

            JSONObject firstList = call(get("/admin/pet-submissions").param("size", "50"), adminOne, null);
            JSONObject secondList = call(get("/admin/pet-submissions").param("size", "50"), adminTwo, null);
            assertEquals(200, firstList.getInt("code"), firstList.toString());
            assertEquals(200, secondList.getInt("code"), secondList.toString());
            assertTrue(containsId(firstList, firstId));
            assertFalse(containsId(firstList, secondId));
            assertTrue(containsId(secondList, secondId));
            assertFalse(containsId(secondList, firstId));
            firstList.getJSONObject("data").getJSONArray("list").forEach(row -> assertEquals(1L, ((JSONObject) row).getLong("shelterId")));
            secondList.getJSONObject("data").getJSONArray("list").forEach(row -> assertEquals(2L, ((JSONObject) row).getLong("shelterId")));

            assertEquals(200, call(get("/admin/pet-submissions/" + firstId), adminOne, null).getInt("code"));
            assertEquals(404, call(get("/admin/pet-submissions/" + firstId), adminTwo, null).getInt("code"));
            assertEquals(404, call(post("/admin/pet-submissions/" + firstId + "/reject"), adminTwo, java.util.Map.of("reason", "不应跨站处理" )).getInt("code"));
            assertEquals(403, call(post("/admin/pet-submissions/" + secondId + "/approve"), adminTwo, java.util.Map.of("shelterId", 1)).getInt("code"));
        } finally {
            if (firstId != null) submissionMapper.deleteById(firstId);
            if (secondId != null) submissionMapper.deleteById(secondId);
        }
    }

    private java.util.Map<String, Object> form(String name, long shelterId) {
        return java.util.Map.of("name", name, "species", "猫", "city", "上海", "shelterId", shelterId);
    }

    private boolean containsId(JSONObject result, Long id) {
        return id != null && result.getJSONObject("data").getJSONArray("list").stream()
                .map(JSONObject.class::cast).anyMatch(row -> id.equals(row.getLong("id")));
    }
}

