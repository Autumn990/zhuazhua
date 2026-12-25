package com.zhuazhua.module.mall.dto;

import lombok.Data;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ActivityForm {
    @NotBlank(message = "活动标题不能为空")
    @Size(max = 64, message = "活动标题最多 64 字")
    private String title;
    @NotNull(message = "请选择公益商品")
    private Long productId;
    @DecimalMin(value = "0.00", message = "抢购价不能为负数")
    private BigDecimal flashPrice = BigDecimal.ZERO;
    @NotNull
    @Min(value = 1, message = "库存必须大于 0")
    private Integer totalStock;
    @NotNull(message = "请设置开始时间")
    private LocalDateTime startTime;
    @NotNull(message = "请设置结束时间")
    private LocalDateTime endTime;
}
