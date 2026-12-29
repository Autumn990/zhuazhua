package com.zhuazhua.module.user.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@Data
public class UserAddressForm {
    @NotBlank(message = "请填写收货人")
    @Size(max = 32, message = "收货人最多 32 字")
    private String receiver;

    @NotBlank(message = "请填写手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误")
    private String receiverPhone;

    @NotBlank(message = "请填写收货地址")
    @Size(max = 128, message = "收货地址最多 128 字")
    private String address;

    @Size(max = 16, message = "标签最多 16 字")
    private String tag;

    private Integer isDefault;
}
