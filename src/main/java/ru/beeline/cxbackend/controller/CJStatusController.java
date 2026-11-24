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
import ru.beeline.cxbackend.dto.CjStatusCreateRequestDto;
import ru.beeline.cxbackend.dto.CjStatusCreateResponseDto;
import ru.beeline.cxbackend.dto.CjStatusDto;
import ru.beeline.cxbackend.service.CJStatusService;

import java.util.List;

@RestController
@RequestMapping("/api/cx/v1/references")
@RequiredArgsConstructor
@Tag(name = "CJ Statuses", description = "Справочник статусов CJ. Просмотр доступен всем авторизованным пользователям. Создание и удаление доступны администратору СХ и администратору.")
public class CJStatusController {

    private final CJStatusService statusService;

    @GetMapping("/cj-status")
    @ApiStandardErrors
    @Operation(
            summary = "Список статусов CJ",
            description = "Возвращает все значения справочника статусов CJ."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список статусов",
            content = @Content(mediaType = "application/json", array = @ArraySchema(schema = @Schema(implementation = CjStatusDto.class)))
    )
    public ResponseEntity<List<CjStatusDto>> list() {
        return ResponseEntity.ok(statusService.list());
    }

    @CustomHeaders
    @PostMapping("/cj-status")
    @ApiStandardErrors
    @ApiErrorCodes({400})
    @Operation(
            summary = "Создание статуса CJ",
            description = "Создаёт значение справочника статусов CJ. Доступ проверяет сервис авторизации.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = false,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjStatusCreateRequestDto.class),
                            examples = @ExampleObject(value = "{\"name\":\"В работе\",\"code\":\"IN_PROGRESS\"}")))
    )
    @ApiResponse(
            responseCode = "201",
            description = "Статус создан",
            content = @Content(mediaType = "application/json", schema = @Schema(implementation = CjStatusCreateResponseDto.class))
    )
    public ResponseEntity<CjStatusCreateResponseDto> create(
            @RequestBody(required = false) CjStatusCreateRequestDto body) {
        Long id = statusService.create(body);
        return ResponseEntity.status(HttpStatus.CREATED).body(new CjStatusCreateResponseDto(id));
    }

    @CustomHeaders
    @DeleteMapping("/cj-status/{id}")
    @ApiStandardErrors
    @ApiErrorCodes({400, 404})
    @Operation(
            summary = "Удаление статуса CJ",
            description = "Удаляет значение справочника, если на него не ссылаются CJ. Доступ проверяет сервис авторизации."
    )
    @ApiResponse(responseCode = "200", description = "Статус удалён")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        statusService.delete(id);
        return ResponseEntity.ok().build();
    }
}
