package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.dto.PetSubmissionForm;
import com.zhuazhua.module.pet.dto.PetSubmissionVO;
import com.zhuazhua.module.pet.service.PetSubmissionService;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@Tag(name = "宠物送养(用户发布)")
@RestController
@RequestMapping("/api/pet-submissions")
public class PetSubmissionController {
    @Resource
    private PetSubmissionService submissionService;

    @Operation(summary = "提交送养申请（需登录，提交后待管理员审核）")
    @PostMapping
    public Result<Long> submit(@RequestBody PetSubmissionForm form) {
        return Result.ok(submissionService.submit(UserHolder.userId(), form));
    }

    @Operation(summary = "我的送养申请列表（可按状态筛选）")
    @GetMapping("/mine")
    public Result<PageResult<PetSubmissionVO>> mine(@RequestParam(required = false) Integer status,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size) {
        return Result.ok(submissionService.mine(UserHolder.userId(), status, page, size));
    }

    @Operation(summary = "我的送养申请详情")
    @GetMapping("/{id}")
    public Result<PetSubmissionVO> detail(@PathVariable Long id) {
        return Result.ok(submissionService.detailForUser(id, UserHolder.userId()));
    }

    @Operation(summary = "修改送养申请（仅待审核/已驳回可改，已驳回修改后重新进入待审核）")
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody PetSubmissionForm form) {
        submissionService.update(id, UserHolder.userId(), form);
        return Result.ok();
    }

    @Operation(summary = "撤回待审核的送养申请")
    @PostMapping("/{id}/withdraw")
    public Result<Void> withdraw(@PathVariable Long id) {
        submissionService.withdraw(id, UserHolder.userId());
        return Result.ok();
    }

    @Operation(summary = "删除已驳回/已撤回的送养申请")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        submissionService.delete(id, UserHolder.userId());
        return Result.ok();
    }
}
