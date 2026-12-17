package com.zhuazhua.module.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class RegisterForm {
    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,20}$", message = "用户名需为 3-20 位字母、数字或下划线")
    private String username;
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度 6-32 位")
    private String password;
    @NotBlank(message = "请再次输入确认密码")
    private String confirmPassword;
    @Size(max = 20, message = "昵称最多 20 字")
    private String nickname;
    @NotBlank(message = "验证码ID不能为空")
    private String captchaId;
    @NotBlank(message = "请输入图片验证码")
    private String captchaCode;
}
