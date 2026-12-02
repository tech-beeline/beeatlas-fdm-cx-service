/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "CjCategoryTreeNodeDto", description = "Узел дерева категорий CJ")
public class CjCategoryTreeNodeDto {

    @Schema(description = "Id категории", example = "1")
    private Long id;

    @Schema(description = "Название категории", example = "Мобильная связь")
    private String name;

    @ArraySchema(schema = @Schema(ref = "#/components/schemas/CjCategoryTreeNodeDto"))
    private List<CjCategoryTreeNodeDto> children = new ArrayList<>();
}
