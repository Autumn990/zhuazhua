package com.zhuazhua.module.user.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class SignVO {
    private boolean signedToday;
    private int continuousDays;
    private int pointsGain;
    private int points;
    /** 本月已签到的日(1-31) */
    private List<Integer> monthSignedDays;
}