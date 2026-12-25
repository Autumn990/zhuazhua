package com.zhuazhua.module.pet.dto;

import lombok.Data;

import java.util.List;

/** 用户送养发布/修改表单。 */
@Data
public class PetSubmissionForm {
    private String city;
    private Long shelterId;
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
}
