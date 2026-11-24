/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "BiByCjStepDto", description = "Привязка BI к шагу CJ")
public class BiByCjStepDto {

    @JsonProperty("id_bi")
    @Schema(description = "Id BI", example = "100")
    private Long idBi;

    @Schema(description = "Порядок BI на шаге", example = "1")
    private Long order;
}
