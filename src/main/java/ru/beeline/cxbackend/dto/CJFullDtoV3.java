package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static ru.beeline.cxbackend.utils.Constant.DATE_FORMAT;
import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CJFullDtoV3 {

    private Long id;

    private String name;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date lastModifiedDate;

    @JsonProperty("draft")
    private Boolean bDraft;

    private Long productId;

    private String dashboardLink;

    private List<StepDtoV3> steps;

    private String userPortrait;

    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date createdDate;

    private UserShortDto author;

    private UserShortDto businessOwner;

    private List<UserShortDto> techOwners;

    private String uniqueIdent;

    private Boolean bpmn;

    @Builder.Default
    private Set<String> tags = new HashSet<>();

    private List<LinkDTO> link;

    private CjTypeDto cjType;

    private CjStatusDto cjStatus;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateStartPlan;

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    private LocalDate dateEndPlan;

    private String userStory;

    @Builder.Default
    private List<CjCategoryDto> categories = new ArrayList<>();

    @Builder.Default
    private List<CjCriteriaValueCardDto> criteria = new ArrayList<>();
}
