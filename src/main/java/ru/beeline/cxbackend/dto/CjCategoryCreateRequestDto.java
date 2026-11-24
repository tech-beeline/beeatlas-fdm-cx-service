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
@Schema(name = "CjCategoryCreateRequestDto", description = "Создание категории CJ")
public class CjCategoryCreateRequestDto {

    @Schema(description = "Название категории", example = "Мобильная связь")
    private String name;

    @Schema(description = "Id родительской категории; null — корневая", example = "1")
    private Long parentId;
}
