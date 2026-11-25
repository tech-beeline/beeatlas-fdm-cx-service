/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "CjCriteriaDto", description = "Критерий CJ (паспорт и настройки оси)")
public class CjCriteriaDto {

    @Schema(description = "Идентификатор критерия", example = "1")
    private Integer id;

    @Schema(description = "Код критерия", example = "criticality")
    private String name;

    @Schema(description = "Название критерия", example = "Критичность")
    private String description;

    @Schema(description = "Тип метрики: continuous | evaluative | discrete", example = "evaluative")
    private String type;

    @Schema(description = "Количество уровней оценки", example = "4")
    private Integer interval;

    @Schema(description = "Шаг оси (только continuous)", nullable = true)
    private Integer threshold;

    @Schema(description = "Обратная ось", example = "false")
    private Boolean revers;

    @Schema(description = "Название минимальной точки оси", example = "Стандартный")
    private String minDesc;

    @Schema(description = "Название максимальной точки оси", example = "Критичный")
    private String maxDesc;
}
