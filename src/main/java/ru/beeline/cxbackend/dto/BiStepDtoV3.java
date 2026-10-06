package ru.beeline.cxbackend.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import ru.beeline.cxbackend.dto.bistep.BiStepE2eItemDto;
import ru.beeline.cxbackend.dto.bistep.BiStepUseCaseItemDto;

import java.util.ArrayList;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BiStepDtoV3 {

    private Integer id;
    private String name;
    private Float latency;
    private String uniqueIdent;
    private String type;
    private Float errorRate;
    private Float rps;
    private String orderTree;
    private List<RelationDto> relations;
    @Builder.Default
    private List<BiStepE2eItemDto> e2e = new ArrayList<>();
    @Builder.Default
    private List<BiStepUseCaseItemDto> useCases = new ArrayList<>();
}
