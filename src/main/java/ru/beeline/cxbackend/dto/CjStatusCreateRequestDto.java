/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Schema(name = "CjStatusCreateRequestDto", description = "Создание статуса CJ")
public class CjStatusCreateRequestDto {

    @Schema(description = "Название статуса", example = "В работе")
    private String name;

    @Schema(description = "Код статуса", example = "IN_PROGRESS")
    private String code;
}
