package com.zhuazhua.module.community.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;
import java.util.List;

@Data
public class PostForm {
    @NotBlank(message = "内容不能为空")
    @Size(max = 2000, message = "内容最多 2000 字")
    private String content;
    @Size(max = 9, message = "最多上传 9 张图片")
    private List<String> images;
    /** 用户选定的封面图（必须是 images 中的一张）；保存时置于 images 首位，列表页只展示该封面。 */
    @Size(max = 255, message = "封面地址过长")
    private String cover;
    @Size(max = 32, message = "城市最多 32 字")
    private String city;
    @Size(max = 32, message = "话题最多 32 字")
    private String topic;
}