package com.zhuazhua.module.community.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class PostVO {
    private Long id;
    private Long userId;
    private String nickname;
    private String avatar;
    private String content;
    private List<String> images;
    /** 列表页展示的封面（即 images 的第一张，由发布时选定的封面决定）。 */
    private String cover;
    private String city;
    private String topic;
    private Integer likeCount;
    private Integer commentCount;
    private boolean liked;
    private boolean followed;
    private LocalDateTime createTime;
}