package com.zhuazhua.module.pet.dto;

import lombok.Data;

import javax.validation.constraints.*;

@Data
public class AdoptForm {
    @NotNull(message = "请选择宠物")
    private Long petId;
    @NotBlank(message = "请填写真实姓名")
    private String realName;
    @NotBlank(message = "请填写手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误")
    private String phone;
    @NotBlank(message = "请填写所在城市")
    private String city;
    private String occupation;
    @NotBlank(message = "请选择居住情况")
    private String housing;
    private Integer hasExperience;
    @NotNull(message = "请确认家人是否同意")
    @Min(value = 1, message = "需家人同意后才能申请")
    private Integer familyAgree;
    @NotBlank(message = "请填写领养原因")
    @Size(max = 1000)
    private String reason;
}