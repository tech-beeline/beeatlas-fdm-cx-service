/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.dto.bistep.BiStepContextDto;
import ru.beeline.cxbackend.dto.bistep.BiStepReferenceProcessDto;
import ru.beeline.cxbackend.service.BiStepContextService;
import ru.beeline.cxbackend.service.BiStepReferenceProcessService;

@RestController
@RequiredArgsConstructor
@Tag(
        name = "BI Step",
        description = "Контекст шага BI: родительский BI и Customer Journey, в которых этот BI используется."
)
@RequestMapping("/api/cx/v1")
public class BiStepController {

    private final BiStepContextService biStepContextService;
    private final BiStepReferenceProcessService biStepReferenceProcessService;

    @GetMapping("/bi-step/{code}/reference-process")
    @CustomHeaders
    @ApiStandardErrors
    @Operation(summary = "Получить сохранённый эталон процесса шага BI")
    @ApiResponse(responseCode = "200", description = "Сохранённый эталон или пара null")
    public BiStepReferenceProcessDto getReferenceProcess(@PathVariable("code") String code) {
        return biStepReferenceProcessService.getByCode(code);
    }

    @PatchMapping("/bi-step/{code}/reference-process")
    @CustomHeaders
    @ApiStandardErrors
    @ApiResponse(responseCode = "502", description = "Не удалось проверить эталон")
    @Operation(summary = "Утвердить или снять эталон процесса шага BI")
    @io.swagger.v3.oas.annotations.parameters.RequestBody(required = true, content = @Content(
            mediaType = "application/json", schema = @Schema(implementation = BiStepReferenceProcessDto.class)))
    public BiStepReferenceProcessDto patchReferenceProcess(@PathVariable("code") String code,
                                                         @RequestBody(required = false) String body) {
        return biStepReferenceProcessService.updateByCode(code, body);
    }

    @GetMapping(value = "/bi-step/{code}")
    @CustomHeaders
    @ApiStandardErrors
    @Operation(
            summary = "Контекст bi-step по code",
            description = "Получения контекста bi-step по его коду (unique_ident): к какому BI принадлежит шаг " +
                    "и в каких CJ этот BI используется. Цепочка bi_steps → business_iteraction → bi_in_cj_step → cj_steps → cj.")
    @ApiResponse(
            responseCode = "200",
            description = "Контекст bi-step",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = BiStepContextDto.class),
                    examples = @ExampleObject(
                            value = "{\"biStep\":{\"id\":1,\"uid\":\"BS-1\",\"name\":\"Шаг\"},"
                                    + "\"bi\":{\"id\":10,\"uid\":\"BI-1\",\"name\":\"BI example\"},"
                                    + "\"cj\":[{\"id\":100,\"uid\":\"CJ-1\",\"name\":\"CJ example\",\"bDraft\":true}]}")))
    public ResponseEntity<BiStepContextDto> getByCode(@PathVariable("code") String code) {
        return ResponseEntity.status(HttpStatus.OK).body(biStepContextService.getByCode(code));
    }
}
