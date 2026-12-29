package com.zhuazhua.module.pet.controller;

import com.zhuazhua.common.PageResult;
import com.zhuazhua.common.Result;
import com.zhuazhua.module.pet.dto.ApproveForm;
import com.zhuazhua.module.pet.dto.PetSubmissionVO;
import com.zhuazhua.module.pet.dto.RejectForm;
import com.zhuazhua.module.pet.service.PetSubmissionService;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.RequireRole;
import com.zhuazhua.security.UserHolder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@Tag(name = "后台-送养审核")
@RequireRole(LoginUser.ROLE_SHELTER_ADMIN)
@RestController
@RequestMapping("/admin/pet-submissions")
public class AdminPetSubmissionController {
    @Resource
    private PetSubmissionService submissionService;

    @Operation(summary = "送养申请审核列表（当前救助站）")
    @GetMapping
    public Result<PageResult<PetSubmissionVO>> page(@RequestParam(required = false) Integer status,
                                                    @RequestParam(required = false) String keyword,
                                                    @RequestParam(required = false) String species,
                                                    @RequestParam(defaultValue = "1") int page,
                                                    @RequestParam(defaultValue = "10") int size) {
        return Result.ok(submissionService.adminPage(status, keyword, species, page, size));
    }

    @Operation(summary = "待审核数量（菜单红点）")
    @GetMapping("/pending-count")
    public Result<Long> pendingCount() {
        return Result.ok(submissionService.pendingCount());
    }

    @Operation(summary = "送养申请详情")
    @GetMapping("/{id}")
    public Result<PetSubmissionVO> detail(@PathVariable Long id) {
        return Result.ok(submissionService.adminDetail(id));
    }

    @Operation(summary = "审核通过：生成宠物档案并归属指定救助站")
    @PostMapping("/{id}/approve")
    public Result<Long> approve(@PathVariable Long id, @RequestBody ApproveForm form) {
        Long shelterId = form == null ? null : form.getShelterId();
        return Result.ok(submissionService.approve(id, UserHolder.userId(), shelterId));
    }

    @Operation(summary = "审核驳回：必须填写驳回原因")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @RequestBody RejectForm form) {
        submissionService.reject(id, UserHolder.userId(), form == null ? null : form.getReason());
        return Result.ok();
    }
}
