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
@Schema(name = "DashboardLinkDTO", description = "Ссылка на дашборд CJ")
public class DashboardLinkDTO {

    @Schema(description = "URL дашборда", example = "https://dashboard.example/cj/1")
    private String dashboardLink;
}