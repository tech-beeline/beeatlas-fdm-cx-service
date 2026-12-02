/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.Getter;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static ru.beeline.cxbackend.utils.Constant.DATE_FORMAT;
import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Data
@Getter
public class CjResponseDtoV2 {

    private Long id;

    private String name;

    private String userPortrait;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date lastModifiedDate;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date deletedDate;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date createdDate;

    @JsonProperty("draft")
    private Boolean bDraft;

    @JsonProperty("productId")
    private Long idProductExt;

    private String dashboardLink;

    private String uniqueIdent;

    private Boolean bpmn;

    private Set<String> tags = new HashSet<>();

    private CjTypeDto cjType;

    private CjStatusDto cjStatus;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateStartPlan;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateEndPlan;

    private String userStory;

    private List<CjCategoryDto> categories = new ArrayList<>();

    private List<CjCriteriaListItemDto> criteria = new ArrayList<>();
}
