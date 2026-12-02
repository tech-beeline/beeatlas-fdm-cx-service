/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(name = "PatchStepDto", description = "Частичное обновление метрик шага BI")
public class PatchStepDto {

    @Schema(description = "Latency, мс", example = "100.0")
    private Float latency;

    @Schema(description = "Error rate", example = "0.1")
    private Float errorRate;

    @Schema(description = "RPS", example = "50.0")
    private Float rps;
}
