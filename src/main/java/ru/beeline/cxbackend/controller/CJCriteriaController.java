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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.dto.CjCriteriaDto;
import ru.beeline.cxbackend.dto.CjCriteriaEvaluationRequestDto;
import ru.beeline.cxbackend.dto.CjCriteriaEvaluationResponseDto;
import ru.beeline.cxbackend.service.CJCriteriaEvaluationService;
import ru.beeline.cxbackend.service.CJCriteriaService;

import java.util.List;

import static ru.beeline.cxbackend.utils.Constant.USER_ID_HEADER;
import static ru.beeline.cxbackend.utils.Constant.USER_ROLES_HEADER;

@RestController
@RequestMapping("/api/cx/v1")
@RequiredArgsConstructor
@Tag(name = "CJ Criteria", description = "Справочник критериев CJ и оценка CJ по критериям. "
        + "Просмотр справочника — всем авторизованным. Создание/изменение справочника — администратору. "
        + "Оценку сохраняет бизнес-владелец или ADMINISTRATOR.")
public class CJCriteriaController {

    private static final String UPSERT_EXAMPLE = "{\"name\":\"criticality\",\"description\":\"Критичность\","
            + "\"type\":\"evaluative\",\"interval\":4,\"threshold\":null,\"revers\":false,"
            + "\"minDesc\":\"Стандартный\",\"maxDesc\":\"Критичный\"}";

    private static final String EVALUATION_REQUEST_EXAMPLE = "{\"value\":3.52,\"grade\":3,"
            + "\"comment\":\"Оценка по методике E2E Criticality Calculator\","
            + "\"details\":{\"gate\":{\"candidate\":true}}}";

    private static final String EVALUATION_RESPONSE_EXAMPLE = "{\"criterion\":{\"id\":1,\"name\":\"criticality\","
            + "\"description\":\"Критичность\"},\"value\":3.52,\"grade\":3,"
            + "\"comment\":\"Оценка по методике E2E Criticality Calculator\","
            + "\"evaluatedBy\":740955,\"evaluatedAt\":\"2026-11-25T12:00:00\"}";

    private final CJCriteriaService criteriaService;
    private final CJCriteriaEvaluationService criteriaEvaluationService;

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

    @CustomHeaders
    @PutMapping("/criterias")
    @ApiStandardErrors
    @ApiErrorCodes({400, 403})
    @Operation(
            summary = "Создание или изменение критерия CJ",
            description = "Upsert по коду (name) без учёта регистра. Доступ проверяет сервис авторизации (ADMINISTRATOR).",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjCriteriaDto.class),
                            examples = @ExampleObject(value = UPSERT_EXAMPLE)))
    )
    @ApiResponse(
            responseCode = "200",
            description = "Критерий создан или обновлён",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CjCriteriaDto.class),
                    examples = @ExampleObject(
                            value = "{\"id\":1,\"name\":\"criticality\",\"description\":\"Критичность\","
                                    + "\"type\":\"evaluative\",\"interval\":4,\"threshold\":null,\"revers\":false,"
                                    + "\"minDesc\":\"Стандартный\",\"maxDesc\":\"Критичный\"}"))
    )
    public ResponseEntity<CjCriteriaDto> upsert(@RequestBody(required = false) CjCriteriaDto body) {
        return ResponseEntity.ok(criteriaService.upsert(body));
    }

    @CustomHeaders
    @DeleteMapping("/criterias/{id}")
    @ApiStandardErrors
    @ApiErrorCodes({400, 403, 404})
    @Operation(
            summary = "Удаление критерия CJ",
            description = "Удаляет критерий, если по нему нет оценок CJ. Доступ проверяет сервис авторизации (ADMINISTRATOR)."
    )
    @ApiResponse(responseCode = "200", description = "Критерий удалён")
    public ResponseEntity<Void> delete(@PathVariable Integer id) {
        criteriaService.delete(id);
        return ResponseEntity.ok().build();
    }

    @CustomHeaders
    @PutMapping("/product/cj/{id}/criteria/{criterionId}")
    @ApiStandardErrors
    @ApiErrorCodes({400, 403, 404})
    @Operation(
            summary = "Сохранение оценки CJ по критерию",
            description = "Upsert оценки в cj_criteria_values. Методику не считает — сохраняет value/grade/details/comment "
                    + "как прислал фронт. Менять может бизнес-владелец CJ или ADMINISTRATOR.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = CjCriteriaEvaluationRequestDto.class),
                            examples = @ExampleObject(value = EVALUATION_REQUEST_EXAMPLE)))
    )
    @ApiResponse(
            responseCode = "200",
            description = "Оценка сохранена",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CjCriteriaEvaluationResponseDto.class),
                    examples = @ExampleObject(value = EVALUATION_RESPONSE_EXAMPLE))
    )
    public ResponseEntity<CjCriteriaEvaluationResponseDto> evaluate(
            @PathVariable("id") Long cjId,
            @PathVariable Integer criterionId,
            @RequestBody(required = false) CjCriteriaEvaluationRequestDto body,
            @RequestHeader(USER_ID_HEADER) Long userId,
            @RequestHeader(value = USER_ROLES_HEADER, required = false) String userRoles) {
        return ResponseEntity.ok(criteriaEvaluationService.evaluate(cjId, criterionId, body, userId, userRoles));
    }
}
