/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;


@Data
@Getter
@Schema(name = "CJTagsDto", description = "Создание/изменение карточки CJ")
public class CJTagsDto {

    @Schema(description = "Название CJ", example = "CJ example")
    private String name;
    @JsonProperty("user_portrait")
    @Schema(description = "Портрет пользователя", example = "portrait")
    private String userPortrait;

    @Schema(description = "Id продукта", example = "10")
    private Long idProduct;

    @JsonIgnore
    private boolean userPortraitProvided = false;

    @JsonIgnore
    private boolean idProductProvided = false;
    @JsonProperty("draft")
    private Boolean bDraft;
    private List<String> tags;

    private Long businessOwner;

    private List<Long> techOwners;

    @JsonIgnore
    private boolean businessOwnerProvided = false;

    @JsonIgnore
    private boolean techOwnersProvided = false;

    private Long cjType;
    private Long cjStatus;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateStartPlan;
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateEndPlan;
    private String userStory;
    private List<Long> categories;

    @Schema(description = "Ссылки CJ (документация, БФТ, макеты и т.п.). "
            + "Create: отсутствует/null/[] — без ссылок. "
            + "PATCH: отсутствует/null — не менять; [] — удалить все; массив — полная замена.")
    private List<LinkDTO> link;

    @JsonIgnore
    private boolean cjTypeProvided = false;
    @JsonIgnore
    private boolean cjStatusProvided = false;
    @JsonIgnore
    private boolean dateStartPlanProvided = false;
    @JsonIgnore
    private boolean dateEndPlanProvided = false;
    @JsonIgnore
    private boolean userStoryProvided = false;
    @JsonIgnore
    private boolean categoriesProvided = false;

    @JsonProperty("user_portrait")
    public void setUserPortrait(String userPortrait) {
        this.userPortrait = userPortrait;
        this.userPortraitProvided = true;
    }

    @JsonProperty("id_product")
    public void setIdProduct(Long idProduct) {
        this.idProduct = idProduct;
        this.idProductProvided = true;
    }

    @JsonProperty("businessOwner")
    public void setBusinessOwner(Long businessOwner) {
        this.businessOwner = businessOwner;
        this.businessOwnerProvided = true;
    }

    @JsonProperty("techOwners")
    public void setTechOwners(List<Long> techOwners) {
        this.techOwners = techOwners;
        this.techOwnersProvided = true;
    }

    public void setCjType(Long cjType) {
        this.cjType = cjType;
        this.cjTypeProvided = true;
    }

    public void setCjStatus(Long cjStatus) {
        this.cjStatus = cjStatus;
        this.cjStatusProvided = true;
    }

    public void setDateStartPlan(LocalDate dateStartPlan) {
        this.dateStartPlan = dateStartPlan;
        this.dateStartPlanProvided = true;
    }

    public void setDateEndPlan(LocalDate dateEndPlan) {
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

    public boolean isUserPortraitProvided() {
        return userPortraitProvided;
    }

    public boolean isIdProductProvided() {
        return idProductProvided;
    }

    public boolean isBusinessOwnerProvided() {
        return businessOwnerProvided;
    }

    public boolean isTechOwnersProvided() {
        return techOwnersProvided;
    }

    public boolean isCjTypeProvided() {
        return cjTypeProvided;
    }

    public boolean isCjStatusProvided() {
        return cjStatusProvided;
    }

    public boolean isDateStartPlanProvided() {
        return dateStartPlanProvided;
    }

    public boolean isDateEndPlanProvided() {
        return dateEndPlanProvided;
    }

    public boolean isUserStoryProvided() {
        return userStoryProvided;
    }

    public boolean isCategoriesProvided() {
        return categoriesProvided;
    }
}
