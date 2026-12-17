package com.zhuazhua.module.shelter.controller;

import com.zhuazhua.common.Result;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.module.community.service.CommunityService;
import com.zhuazhua.module.mall.service.MallService;
import com.zhuazhua.module.pet.dto.PetQuery;
import com.zhuazhua.module.pet.service.PetService;
import com.zhuazhua.module.shelter.entity.Shelter;
import com.zhuazhua.module.shelter.mapper.ShelterMapper;
import com.zhuazhua.security.Anonymous;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    @Operation(summary = "首页聚合（M01/W01）：待领养宠物、抢购活动（可按 city 过滤）、热门动态")
    @GetMapping("/home")
    public Result<Map<String, Object>> home(@RequestParam(required = false) String city) {
        PetQuery q = new PetQuery();
        q.setStatus(0);
        q.setPageSize(6);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pets", petService.page(q).getList());
        m.put("activities", mallService.activities(true, city));
        m.put("posts", communityService.feed(UserHolder.userId(), "recommend", null, 1, 5).getList());
        return Result.ok(m);
    }

    @Operation(summary = "搜索（M02）：宠物 + 动态")
    @GetMapping("/search")
    public Result<Map<String, Object>> search(@RequestParam String keyword) {
        PetQuery q = new PetQuery();
        q.setKeyword(keyword);
        q.setPageSize(20);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("pets", petService.page(q).getList());
        m.put("products", mallService.products(null, keyword, 1, 1, 10).getList());
        return Result.ok(m);
    }

    @Operation(summary = "救助站列表（公开，用于送养审核选择归属救助站等）")
    @GetMapping("/shelters")
    public Result<List<Shelter>> shelters() {
        return Result.ok(shelterMapper.selectList(new LambdaQueryWrapper<Shelter>().orderByAsc(Shelter::getId)));
    }

    @Operation(summary = "救助站公开资料")
    @GetMapping("/shelters/{id}")
    public Result<Shelter> shelter(@PathVariable Long id) {
        Shelter s = shelterMapper.selectById(id);
        if (s == null) {
            throw new com.zhuazhua.common.BizException(com.zhuazhua.common.ErrorCode.NOT_FOUND, "救助站不存在");
        }
        return Result.ok(s);
    }
}