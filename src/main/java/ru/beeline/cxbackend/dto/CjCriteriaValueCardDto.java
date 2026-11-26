/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.Date;

import static ru.beeline.cxbackend.utils.Constant.DATE_FORMAT;
import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "CjCriteriaValueCardDto", description = "Оценка CJ по критерию в карточке")
public class CjCriteriaValueCardDto {

    @Schema(description = "Идентификатор критерия", example = "1")
    private Integer id;

    @Schema(description = "Код критерия", example = "criticality")
    private String name;

    @Schema(description = "Название критерия", example = "Критичность")
    private String description;

    @Schema(description = "Коэффициент", example = "3.52")
    private BigDecimal value;

    @Schema(description = "Значение (grade)", example = "3")
    private Integer grade;

    @Schema(description = "Комментарий")
    private String comment;

    @Schema(description = "Снимок калькулятора")
    private JsonNode details;

    @Schema(description = "Кто оценил", example = "740955")
    private Long evaluatedBy;

    @Schema(description = "Когда оценено", example = "2026-11-25 12:00:00")
    @JsonFormat(pattern = DATE_FORMAT, timezone = DATE_TIMEZONE)
    private Date evaluatedAt;
}
