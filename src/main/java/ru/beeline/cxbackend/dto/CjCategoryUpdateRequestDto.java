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
@Schema(name = "CjCategoryUpdateRequestDto", description = "Частичное изменение категории CJ")
public class CjCategoryUpdateRequestDto {

    @Schema(description = "Новое название категории", example = "Мобильная связь")
    private String name;

    @Schema(description = "Id родительской категории; null — сделать корневой", example = "1")
    private Long parentId;
}
