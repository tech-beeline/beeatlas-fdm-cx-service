/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "CjCriteriaListItemDto", description = "Оценка критерия в элементе списка CJ")
public class CjCriteriaListItemDto {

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
}
