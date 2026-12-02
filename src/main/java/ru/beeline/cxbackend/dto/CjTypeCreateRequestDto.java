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
@Schema(name = "CjTypeCreateRequestDto", description = "Создание типа CJ")
public class CjTypeCreateRequestDto {

    @Schema(description = "Название типа", example = "Основной")
    private String name;

    @Schema(description = "Код типа", example = "MAIN")
    private String code;
}
