/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.dto.CjCategoryCreateRequestDto;
import ru.beeline.cxbackend.dto.CjCategoryCreateResponseDto;
import ru.beeline.cxbackend.dto.CjCategoryUpdateRequestDto;
import ru.beeline.cxbackend.service.CJCategoryService;

@RestController
@RequestMapping("/api/cx/v1/references")
@RequiredArgsConstructor
@Tag(name = "CJ Categories", description = "Справочник категорий CJ. Создание и изменение доступны администратору СХ и администратору.")
public class CJCategoryController {

    private final CJCategoryService categoryService;

    @CustomHeaders
    @PostMapping(value = "/cj-category", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Создание категории CJ",
            description = "Создаёт корневую или вложенную категорию. Доступ проверяет сервис авторизации."
    )
    @ApiResponse(
            responseCode = "201",
            description = "Категория создана",
            content = @Content(schema = @Schema(implementation = CjCategoryCreateResponseDto.class))
    )
    public ResponseEntity<CjCategoryCreateResponseDto> create(@RequestBody(required = false) CjCategoryCreateRequestDto body) {
        Long id = categoryService.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(new CjCategoryCreateResponseDto(id));
    }

    @CustomHeaders
    @PatchMapping(value = "/cj-category/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Изменение категории CJ",
            description = "Переименовывает категорию и/или переносит её к другому родителю. Меняются только переданные поля. Доступ проверяет сервис авторизации."
    )
    @ApiResponse(responseCode = "200", description = "Категория изменена")
    public ResponseEntity<Void> update(@PathVariable Long id,
                                       @RequestBody(required = false) CjCategoryUpdateRequestDto body) {
        categoryService.update(id, body);
        return ResponseEntity.ok().build();
    }
}
