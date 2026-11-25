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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.dto.CjCriteriaDto;
import ru.beeline.cxbackend.service.CJCriteriaService;

import java.util.List;

@RestController
@RequestMapping("/api/cx/v1")
@RequiredArgsConstructor
@Tag(name = "CJ Criteria", description = "Справочник критериев CJ. Просмотр доступен всем авторизованным пользователям.")
public class CJCriteriaController {

    private final CJCriteriaService criteriaService;

    @GetMapping("/criterias")
    @ApiStandardErrors
    @Operation(
            summary = "Список критериев CJ",
            description = "Возвращает справочник критериев с настройками оси для шкалы и калькулятора."
    )
    @ApiResponse(
            responseCode = "200",
            description = "Список критериев",
            content = @Content(
                    mediaType = "application/json",
                    array = @ArraySchema(schema = @Schema(implementation = CjCriteriaDto.class)),
                    examples = @ExampleObject(
                            value = "[{\"id\":1,\"name\":\"criticality\",\"description\":\"Критичность\","
                                    + "\"type\":\"evaluative\",\"interval\":4,\"threshold\":null,\"revers\":false,"
                                    + "\"minDesc\":\"Стандартный\",\"maxDesc\":\"Критичный\"}]"))
    )
    public ResponseEntity<List<CjCriteriaDto>> list() {
        return ResponseEntity.ok(criteriaService.list());
    }
}
