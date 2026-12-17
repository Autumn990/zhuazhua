package com.zhuazhua.module.mall.dto;

import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

/** 宠物用品购买下单表单。 */
@Data
public class SupplyOrderForm {
    @Min(value = 1, message = "购买数量至少 1 件")
    @Max(value = 99, message = "单次最多购买 99 件")
    private Integer quantity = 1;

    @NotBlank(message = "请填写收货人")
    @Size(max = 32, message = "收货人最多 32 字")
    private String receiver;

    @NotBlank(message = "请填写手机号")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式错误")
    private String receiverPhone;

    @NotBlank(message = "请填写收货地址")
    @Size(max = 128, message = "收货地址最多 128 字")
    private String address;
}
