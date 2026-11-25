/*
 * Copyright (c) 2024 PJSC VimpelCom
 */
package ru.beeline.cxbackend.dto.bistep;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.ALWAYS)
public record BiStepReferenceProcessDto(String type, String code) {
}
