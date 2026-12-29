package com.zhuazhua.module.user.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class UpdateProfileForm {
    @Size(min = 1, max = 20, message = "昵称长度 1-20")
    @Pattern(regexp = ".*\\S.*", message = "昵称不能为空白")
    private String nickname;
    @Size(max = 255, message = "头像地址过长")
    @Pattern(regexp = "^$|^(?:/files/|/static/).+", message = "头像地址非法")
    private String avatar;
    @Min(0)
    @Max(2)
    private Integer gender;
    @Size(max = 32, message = "城市最多 32 字")
    private String city;
    @Size(max = 200, message = "简介最多 200 字")
    private String bio;
}
