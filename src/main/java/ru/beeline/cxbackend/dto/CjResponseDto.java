/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static ru.beeline.cxbackend.utils.Constant.DATE_FORMAT;
import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Data
@Schema(name = "CjResponseDto", description = "Карточка CJ в списках")
public class CjResponseDto {

    private Long id;

    private String name;

    @JsonProperty("user_portrait")
    private String userPortrait;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date lastModifiedDate;

    private Date deletedDate;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date createdDate;

    @JsonProperty("draft")
    private Boolean bDraft;

    @JsonProperty("id_user_profile")
    private Long authorId;

    @JsonProperty("id_product")
    private Long idProductExt;

    private String uniqueIdent;

    private Boolean bpmn;

    private Long businessOwner;

    private List<Long> techOwners;

    private CjTypeDto cjType;

    private CjStatusDto cjStatus;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateStartPlan;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateEndPlan;

    private String userStory;

    private List<CjCategoryDto> categories = new ArrayList<>();
}
