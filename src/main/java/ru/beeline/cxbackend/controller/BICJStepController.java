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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.beeline.cxbackend.annotation.ApiErrorCodes;
import ru.beeline.cxbackend.annotation.ApiStandardErrors;
import ru.beeline.cxbackend.annotation.CustomHeaders;
import ru.beeline.cxbackend.dto.BIDto;
import ru.beeline.cxbackend.dto.BiByCjStepDto;
import ru.beeline.cxbackend.dto.CjResponseDto;
import ru.beeline.cxbackend.service.BusinessInteractionService;

import java.util.List;

@RestController
@RequestMapping(value = "/api/cx/v1")
@Tag(
        name = "BI by CjStep",
        description = "Привязка BI к шагам CJ: получить BI по шагу CJ, получить CJ по BI, привязать/отвязать BI к шагу CJ."
)
public class BICJStepController {

    @Autowired
    private BusinessInteractionService businessInteractionService;

    @GetMapping("/product/cj/step/{id}/bi")
    @CustomHeaders
    @ApiStandardErrors
    @ApiErrorCodes({401, 403, 404, 500})
    @Operation(summary = "BI по шагу CJ", description = "Возвращает список BI, привязанных к шагу CJ по id шага.")
    @ApiResponse(
            responseCode = "200",
            description = "Список BI",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = BIDto[].class),
                    examples = @ExampleObject(
                            value = "[{\"id\":1,\"name\":\"BI example\",\"draft\":true,\"id_product\":10}]"))
    )
    public ResponseEntity<List<BIDto>> getBIByCJStep(@PathVariable(value = "id") Long idStep) {
        return ResponseEntity
                .status(HttpStatus.OK)
                .body(businessInteractionService.getBIByStepId(idStep));
    }

    @GetMapping("/product/cj/step/bi/{id}")
    @CustomHeaders
    @ApiStandardErrors
    @ApiErrorCodes({401, 403, 404, 500})
    @Operation(summary = "CJ по BI", description = "Возвращает список CJ, в которых используется BI по id BI.")
    @ApiResponse(
            responseCode = "200",
            description = "Список CJ",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = CjResponseDto[].class),
                    examples = @ExampleObject(
                            value = "[{\"id\":1,\"name\":\"CJ example\",\"user_portrait\":\"portrait\",\"draft\":true,\"id_product\":10,\"uniqueIdent\":\"CJ-1\"}]"))
    )
    public ResponseEntity<List<CjResponseDto>> getCJsByBiId(@PathVariable(value = "id") Long id) {
        return ResponseEntity
                .status(HttpStatus.OK)
                .body(businessInteractionService.getCJByBIID(id));
    }

    @PutMapping("/product/cj/step/{id}/bi")
    @CustomHeaders
    @ApiStandardErrors
    @ApiErrorCodes({400, 401, 403, 404, 500})
    @Operation(
            summary = "Привязка BI к шагу CJ",
            description = "Создаёт/обновляет привязку BI к шагу CJ.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = BiByCjStepDto.class),
                            examples = @ExampleObject(value = "{\"id_bi\":100,\"order\":1}")))
    )
    @ApiResponse(responseCode = "200", description = "Привязка сохранена")
    public ResponseEntity<Void> editBIByCJStep(@PathVariable(value = "id") Long idStep,
                                               @RequestBody BiByCjStepDto bi) {
        businessInteractionService.editBIByStepId(idStep, bi);
        return ResponseEntity
                .status(HttpStatus.OK)
                .build();
    }

    @DeleteMapping("/product/cj/step/{id_step}/bi/{id}")
    @CustomHeaders
    @ApiStandardErrors
    @ApiErrorCodes({401, 403, 404, 500})
    @Operation(summary = "Удаление BI из шага CJ", description = "Удаляет связь BI с шагом CJ.")
    @ApiResponse(responseCode = "200", description = "Связь удалена")
    public ResponseEntity<Void> DeleteBIByCJStep(@PathVariable(value = "id_step") Long idStep,
                                                 @PathVariable(value = "id") Long idBi) {
        businessInteractionService.deleteBIByStepId(idStep, idBi);
        return ResponseEntity
                .status(HttpStatus.OK)
                .build();
    }
}
