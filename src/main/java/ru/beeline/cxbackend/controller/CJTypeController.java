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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.dto.CjTypeCreateRequestDto;
import ru.beeline.cxbackend.dto.CjTypeCreateResponseDto;
import ru.beeline.cxbackend.dto.CjTypeDto;
import ru.beeline.cxbackend.service.CJTypeService;

import java.util.List;

@RestController
@RequestMapping("/api/cx/v1/references")
@RequiredArgsConstructor
@Tag(name = "CJ Types", description = "Справочник типов CJ. Просмотр доступен всем авторизованным пользователям. Создание и удаление доступны администратору СХ и администратору.")
public class CJTypeController {

    private final CJTypeService typeService;

    @GetMapping("/cj-type")
    @ApiStandardErrors
    @Operation(
            summary = "Список типов CJ",
            description = "Возвращает все значения справочника типов CJ."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список типов",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = CjTypeDto.class)))
    )
    public ResponseEntity<List<CjTypeDto>> list() {
        return ResponseEntity.ok(typeService.list());
    }

    @CustomHeaders
    @PostMapping("/cj-type")
    @ApiStandardErrors
    @ApiErrorCodes({400})
    @Operation(
            summary = "Создание типа CJ",
            description = "Создаёт значение справочника типов CJ. Доступ проверяет сервис авторизации.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = false,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjTypeCreateRequestDto.class),
                            examples = @ExampleObject(value = "{\"name\":\"Основной\",\"code\":\"MAIN\"}")))
    )
    @ApiResponse(
            responseCode = "201",
            description = "Тип создан",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CjTypeCreateResponseDto.class))
    )
    public ResponseEntity<CjTypeCreateResponseDto> create(
            @RequestBody(required = false) CjTypeCreateRequestDto body) {
        Long id = typeService.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(new CjTypeCreateResponseDto(id));
    }

    @CustomHeaders
    @DeleteMapping("/cj-type/{id}")
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Удаление типа CJ",
            description = "Удаляет значение справочника, если на него не ссылаются CJ. Доступ проверяет сервис авторизации."
    )
    @ApiResponse(responseCode = "200", description = "Тип удалён")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        typeService.delete(id);
        return ResponseEntity.ok().build();
    }
}
