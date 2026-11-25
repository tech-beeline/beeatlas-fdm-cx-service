/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Date;

import static ru.beeline.cxbackend.utils.Constant.DATE_TIMEZONE;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "CjCriteriaEvaluationResponseDto", description = "Сохранённая оценка CJ по критерию")
public class CjCriteriaEvaluationResponseDto {

    @Schema(description = "Критерий")
    private CriterionRef criterion;

    @Schema(description = "Коэффициент", example = "3.52")
    private BigDecimal value;

    @Schema(description = "Значение критерия (grade)", example = "3")
    private Integer grade;

    @Schema(description = "Комментарий", example = "Оценка по методике E2E Criticality Calculator")
    private String comment;

    @Schema(description = "Кто оценил", example = "740955")
    private Long evaluatedBy;

    @Schema(description = "Когда оценено", example = "2026-11-25T12:00:00")
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss", timezone = DATE_TIMEZONE)
    private Date evaluatedAt;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(name = "CjCriteriaEvaluationCriterionRef", description = "Краткий паспорт критерия")
    public static class CriterionRef {
        @Schema(description = "Идентификатор", example = "1")
        private Integer id;

        @Schema(description = "Код", example = "criticality")
        private String name;

        @Schema(description = "Название", example = "Критичность")
        private String description;
    }
}
