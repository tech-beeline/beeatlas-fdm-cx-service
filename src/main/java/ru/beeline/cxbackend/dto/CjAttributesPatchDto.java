/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;

import java.util.Date;
import java.util.List;

import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Getter
public class CjAttributesPatchDto {

    private String name;
    private String userPortrait;
    private Long cjType;
    private Long cjStatus;
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = DATE_TIMEZONE)
    private Date dateStartPlan;
    @JsonFormat(pattern = "yyyy-MM-dd", timezone = DATE_TIMEZONE)
    private Date dateEndPlan;
    private String userStory;
    private List<Long> categories;
    private List<String> tags;
    private Long businessOwner;
    private List<Long> techOwners;
    private Long idProduct;
    private String dashboardLink;

    @JsonIgnore
    private boolean nameProvided;
    @JsonIgnore
    private boolean userPortraitProvided;
    @JsonIgnore
    private boolean cjTypeProvided;
    @JsonIgnore
    private boolean cjStatusProvided;
    @JsonIgnore
    private boolean dateStartPlanProvided;
    @JsonIgnore
    private boolean dateEndPlanProvided;
    @JsonIgnore
    private boolean userStoryProvided;
    @JsonIgnore
    private boolean categoriesProvided;
    @JsonIgnore
    private boolean tagsProvided;
    @JsonIgnore
    private boolean businessOwnerProvided;
    @JsonIgnore
    private boolean techOwnersProvided;
    @JsonIgnore
    private boolean idProductProvided;
    @JsonIgnore
    private boolean dashboardLinkProvided;

    public void setName(String name) {
        this.name = name;
        this.nameProvided = true;
    }

    @JsonProperty("user_portrait")
    public void setUserPortrait(String userPortrait) {
        this.userPortrait = userPortrait;
        this.userPortraitProvided = true;
    }

    public void setCjType(Long cjType) {
        this.cjType = cjType;
        this.cjTypeProvided = true;
    }

    public void setCjStatus(Long cjStatus) {
        this.cjStatus = cjStatus;
        this.cjStatusProvided = true;
    }

    public void setDateStartPlan(Date dateStartPlan) {
        this.dateStartPlan = dateStartPlan;
        this.dateStartPlanProvided = true;
    }

    public void setDateEndPlan(Date dateEndPlan) {
        this.dateEndPlan = dateEndPlan;
        this.dateEndPlanProvided = true;
    }

    public void setUserStory(String userStory) {
        this.userStory = userStory;
        this.userStoryProvided = true;
    }

    public void setCategories(List<Long> categories) {
        this.categories = categories;
        this.categoriesProvided = true;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
        this.tagsProvided = true;
    }

    public void setBusinessOwner(Long businessOwner) {
        this.businessOwner = businessOwner;
        this.businessOwnerProvided = true;
    }

    public void setTechOwners(List<Long> techOwners) {
        this.techOwners = techOwners;
        this.techOwnersProvided = true;
    }

    @JsonProperty("id_product")
    public void setIdProduct(Long idProduct) {
        this.idProduct = idProduct;
        this.idProductProvided = true;
    }

    public void setDashboardLink(String dashboardLink) {
        this.dashboardLink = dashboardLink;
        this.dashboardLinkProvided = true;
    }
}
