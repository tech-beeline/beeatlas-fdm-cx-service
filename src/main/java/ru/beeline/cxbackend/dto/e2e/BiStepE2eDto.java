/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.dto.e2e;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseItemDto;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BiStepE2eDto {

    private String uid;
    private String name;
    @Builder.Default
    private List<String> e2eCodes = new ArrayList<>();
    @Builder.Default
    private List<BiStepUseCaseItemDto> useCases = new ArrayList<>();
}
