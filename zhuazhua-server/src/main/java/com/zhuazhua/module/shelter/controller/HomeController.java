package com.zhuazhua.module.shelter.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.community.service.CommunityService;
import com.zhuazhua.module.mall.service.MallService;
import com.zhuazhua.module.pet.dto.PetQuery;
import com.zhuazhua.module.pet.entity.Pet;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.module.shelter.service.ShelterService;
import com.zhuazhua.security.Anonymous;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Anonymous
@Tag(name = "首页/搜索/救助站")
@RestController
@RequestMapping("/api")
public class HomeController {
    @Resource
    private PetService petService;
    @Resource
    private MallService mallService;
    @Resource
    private CommunityService communityService;
    @Resource
    private ShelterMapper shelterMapper;
    @Autowired(required = false)
    private ShelterService shelterService;

    @Operation(summary = "首页聚合：待领养宠物（同城优先、无则回退全站）、抢购活动（可按 city 过滤）、热门动态")
    @GetMapping("/home")
    public Result<Map<String, Object>> home(@RequestParam(required = false) String city) {
        PetQuery q = new PetQuery();
        q.setStatus(0);
        q.setPageSize(6);
        List<Pet> pets;
        if (StringUtils.hasText(city)) {
            q.setCity(city);
            pets = petService.page(q).getList();
            if (pets.isEmpty()) {
                q.setCity(null);
                pets = petService.page(q).getList();
            }
        } else {
            pets = petService.page(q).getList();
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pets", pets);
        m.put("activities", mallService.activities(true, city));
        m.put("posts", communityService.feed(UserHolder.userId(), "recommend", null, 1, 5).getList());
        return Result.ok(m);
    }

    @Operation(summary = "综合搜索：宠物 + 用品商品 + 社区动态")
    @GetMapping("/search")
    public Result<Map<String, Object>> search(@RequestParam String keyword) {
        Map<String, Object> m = new LinkedHashMap<>();
        if (!StringUtils.hasText(keyword)) {
            m.put("pets", java.util.Collections.emptyList());
            m.put("products", java.util.Collections.emptyList());
            m.put("posts", java.util.Collections.emptyList());
            return Result.ok(m);
        }
        String kw = keyword.trim();
        PetQuery q = new PetQuery();
        q.setKeyword(kw);
        q.setPageSize(20);
        m.put("pets", petService.page(q).getList());
        m.put("products", mallService.products(null, kw, 1, 1, 10).getList());
        m.put("posts", communityService.searchPosts(kw, UserHolder.userId(), 10));
        return Result.ok(m);
    }

    @Operation(summary = "救助站列表（公开，用于送养审核选择归属救助站等）")
    @GetMapping("/shelters")
    public Result<List<Shelter>> shelters() {
        List<Shelter> list = shelterMapper.selectList(new LambdaQueryWrapper<Shelter>().orderByAsc(Shelter::getId));
        list.forEach(HomeController::sanitizePublic);
        return Result.ok(list);
    }

    @Operation(summary = "救助站公开资料")
    @GetMapping("/shelters/{id}")
    public Result<Shelter> shelter(@PathVariable Long id) {
        Shelter s = shelterMapper.selectById(id);
        if (s == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "救助站不存在");
        }
        if (shelterService != null) {
            shelterService.recordPageView(s.getId());
        }
        return Result.ok(sanitizePublic(s));
    }

    private static Shelter sanitizePublic(Shelter s) {
        if (s != null) {
            s.setCertImage(null);
        }
        return s;
    }
}
