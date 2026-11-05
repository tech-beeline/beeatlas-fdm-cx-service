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
import ru.beeline.cxbackend.service.CJCategoryService;

import static ru.beeline.cxbackend.utils.Constant.USER_ID_HEADER;
import static ru.beeline.cxbackend.utils.Constant.USER_PERMISSION_HEADER;
import static ru.beeline.cxbackend.utils.Constant.USER_PRODUCTS_IDS_HEADER;
import static ru.beeline.cxbackend.utils.Constant.USER_ROLES_HEADER;

@RestController
@RequestMapping("/api/cx/v1/references")
@RequiredArgsConstructor
@Tag(name = "CJ Categories", description = "Справочник категорий CJ. Создание доступно администратору СХ.")
public class CJCategoryController {

    private final CJCategoryService categoryService;

    @CustomHeaders
    @PostMapping(value = "/cj-category", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @ApiStandardErrors
    @ApiErrorCodes({400, 403, 404})
    @Operation(
            summary = "Создание категории CJ",
            description = "Создаёт корневую или вложенную категорию. Нужна роль CX_ADMINISTRATOR или ADMINISTRATOR в user-roles."
    )
    @ApiResponse(
            responseCode = "201",
            description = "Категория создана",
            content = @Content(schema = @Schema(implementation = CjCategoryCreateResponseDto.class))
    )
    public ResponseEntity<CjCategoryCreateResponseDto> create(
            @RequestHeader(value = USER_ID_HEADER, required = false) String userId,
            @RequestHeader(value = USER_ROLES_HEADER, required = false) String userRoles,
            @RequestHeader(value = USER_PERMISSION_HEADER, required = false) String userPermission,
            @RequestHeader(value = USER_PRODUCTS_IDS_HEADER, required = false) String userProductIds,
            @RequestBody(required = false) CjCategoryCreateRequestDto body) {
        Long id = categoryService.create(userId, userRoles, userPermission, userProductIds, body);
        return ResponseEntity.status(HttpStatus.CREATED).body(new CjCategoryCreateResponseDto(id));
    }
}
