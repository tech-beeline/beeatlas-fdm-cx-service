/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "CjCriteriaEvaluationRequestDto", description = "Оценка CJ по критерию (результат фронт-калькулятора)")
public class CjCriteriaEvaluationRequestDto {

    @Schema(description = "Коэффициент от фронт-калькулятора", example = "3.52", requiredMode = Schema.RequiredMode.REQUIRED)
    private BigDecimal value;

    @Schema(description = "Значение критерия (grade), назначенное фронтом", example = "3", requiredMode = Schema.RequiredMode.REQUIRED)
    private Integer grade;

    @Schema(description = "Комментарий к оценке", example = "Оценка по методике E2E Criticality Calculator")
    private String comment;

    @Schema(description = "Снимок калькулятора (не интерпретируется сервером)")
    private JsonNode details;
}
