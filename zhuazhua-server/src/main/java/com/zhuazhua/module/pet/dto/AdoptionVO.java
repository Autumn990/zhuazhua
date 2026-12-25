package com.zhuazhua.module.pet.dto;

import com.zhuazhua.module.pet.entity.AdoptionApplication;
import com.zhuazhua.module.pet.entity.ApplicationTimeline;
import lombok.Data;

import java.util.List;

@Data
public class AdoptionVO {
    private AdoptionApplication application;
    private Long petId;
    private String petName;
    private String petCover;
    private String shelterName;
    private String applicantNickname;
    private List<ApplicationTimeline> timeline;
}
