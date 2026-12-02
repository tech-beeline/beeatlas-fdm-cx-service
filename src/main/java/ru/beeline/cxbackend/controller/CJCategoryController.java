/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.dto.CjCategoryCreateRequestDto;
import ru.beeline.cxbackend.dto.CjCategoryCreateResponseDto;
import ru.beeline.cxbackend.dto.CjCategoryDto;
import ru.beeline.cxbackend.dto.CjCategoryTreeNodeDto;
import ru.beeline.cxbackend.dto.CjCategoryUpdateRequestDto;
import ru.beeline.cxbackend.service.CJCategoryService;

import java.util.List;

import static ru.beeline.cxbackend.utils.Constant.USER_ID_HEADER;

@RestController
@RequestMapping("/api/cx/v1/references")
@RequiredArgsConstructor
@Tag(name = "CJ Categories", description = "Справочник категорий CJ. Просмотр списка и дерева доступен всем авторизованным пользователям. Создание, изменение и удаление доступны администратору СХ и администратору.")
public class CJCategoryController {

    private final CJCategoryService categoryService;

    @GetMapping("/cj-category")
    @ApiStandardErrors
    @ApiErrorCodes({401, 403, 404, 500})
    @Operation(
            summary = "Список категорий CJ",
            description = "Возвращает все категории плоским списком с parentId. Доступен всем авторизованным пользователям."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список категорий",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = CjCategoryDto.class)))
    )
    public ResponseEntity<List<CjCategoryDto>> list() {
        return ResponseEntity.ok(categoryService.list());
    }

    @GetMapping("/cj-category/tree")
    @ApiStandardErrors
    @ApiErrorCodes({401, 403, 404, 500})
    @Operation(
            summary = "Дерево категорий CJ",
            description = "Возвращает все категории иерархией от корней. Доступен всем авторизованным пользователям."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Дерево категорий",
            content = @Content(
                    mediaType = "application/json",
                    array = @ArraySchema(schema = @Schema(implementation = CjCategoryTreeNodeDto.class)),
                    examples = @ExampleObject(
                            value = "[{\"id\":1,\"name\":\"Корень\",\"children\":[{\"id\":2,\"name\":\"Дочерняя\",\"children\":[]}]}]"))
    )
    public ResponseEntity<List<CjCategoryTreeNodeDto>> tree() {
        return ResponseEntity.ok(categoryService.tree());
    }

    @CustomHeaders
    @PostMapping("/cj-category")
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Создание категории CJ",
            description = "Создаёт корневую или вложенную категорию. Доступ проверяет сервис авторизации.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = false,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjCategoryCreateRequestDto.class),
                            examples = @ExampleObject(
                                    value = "{\"name\":\"Мобильная связь\",\"parentId\":1}")))
    )
    @ApiResponse(
            responseCode = "201",
            description = "Категория создана",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CjCategoryCreateResponseDto.class))
    )
    public ResponseEntity<CjCategoryCreateResponseDto> create(
            @RequestBody(required = false) CjCategoryCreateRequestDto body,
            @RequestHeader(USER_ID_HEADER) Long userId) {
        Long id = categoryService.create(body, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(new CjCategoryCreateResponseDto(id));
    }

    @CustomHeaders
    @PatchMapping("/cj-category/{id}")
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Изменение категории CJ",
            description = "Переименовывает категорию и/или переносит её к другому родителю. Меняются только переданные поля. Доступ проверяет сервис авторизации.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = false,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjCategoryUpdateRequestDto.class),
                            examples = @ExampleObject(
                                    value = "{\"name\":\"Мобильная связь\",\"parentId\":1}")))
    )
    @ApiResponse(responseCode = "200", description = "Категория изменена")
    public ResponseEntity<Void> update(
            @PathVariable Long id,
            @RequestBody(required = false) CjCategoryUpdateRequestDto body,
            @RequestHeader(USER_ID_HEADER) Long userId) {
        categoryService.update(id, body, userId);
        return ResponseEntity.ok().build();
    }

    @CustomHeaders
    @DeleteMapping("/cj-category/{id}")
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Удаление категории CJ",
            description = "Удаляет категорию, если у неё нет дочерних категорий и привязанных CJ. Доступ проверяет сервис авторизации."
    )
    @ApiResponse(responseCode = "200", description = "Категория удалена")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.ok().build();
    }
}
