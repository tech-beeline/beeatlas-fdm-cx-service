/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class CjBpmnCreateForm {

    private String name;
    private String userPortrait;
    private Long idProduct;
    private Long businessOwner;
    private List<Long> techOwners;
    private List<String> tags;
    private Long cjType;
    private Long cjStatus;
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateStartPlan;
    @DateTimeFormat(pattern = "yyyy-MM-dd")
    private LocalDate dateEndPlan;
    private String userStory;
    private List<Long> categories;
    private String link;

    public void setUser_portrait(String userPortrait) {
        this.userPortrait = userPortrait;
    }

    public void setId_product(Long idProduct) {
        this.idProduct = idProduct;
    }
}
