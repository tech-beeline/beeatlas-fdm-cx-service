/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "CjStepDto", description = "Создание/изменение шага CJ")
public class CjStepDto {

    @Schema(description = "Название шага", example = "Оформление")
    private String name;

    @Schema(description = "Порядок шага", example = "1")
    private Integer order;

    @Schema(description = "Описание шага", example = "Клиент оформляет заявку")
    private String description;
}
