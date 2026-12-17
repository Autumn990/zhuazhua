package com.zhuazhua.module.pet.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 送养申请视图（用户端/管理端共用）。 */
@Data
public class PetSubmissionVO {
    private Long id;
    private Long userId;
    private String publisherNickname;
    private String publisherAvatar;
    private String city;
    private String name;
    private String species;
    private String breed;
    private Integer gender;
    private Integer ageMonth;
    private String size;
    private Integer vaccinated;
    private Integer neutered;
    private Integer dewormed;
    private String health;
    private String personality;
    private String story;
    private String cover;
    private List<String> images;
    private Integer status;
    private String statusText;
    private String rejectReason;
    private Long reviewerId;
    private String reviewerName;
    private LocalDateTime reviewTime;
    private Long shelterId;
    private String shelterName;
    private Long petId;
    /** 管理端：按发布人城市推荐的归属救助站。 */
    private Long suggestedShelterId;
    private String suggestedShelterName;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
