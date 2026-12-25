package com.zhuazhua.module.pet.dto;

import lombok.Data;

@Data
public class PetQuery {
    private String species;
    private Integer gender;
    private String size;
    private Integer ageMin;
    private Integer ageMax;
    private Integer status;
    private Integer neutered;
    private Integer vaccinated;
    private String keyword;
    private String city;
    private int page = 1;
    private int pageSize = 12;
}
