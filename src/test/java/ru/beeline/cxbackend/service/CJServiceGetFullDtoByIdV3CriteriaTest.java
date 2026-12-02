/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.domain.cj.CJCriteriaValue;
import ru.beeline.cxbackend.dto.CJFullDtoV3;
import ru.beeline.cxbackend.dto.CjCriteriaValueCardDto;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.CJCategoryRepository;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;
import ru.beeline.cxbackend.repository.CJCriteriaValueRepository;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJStepRepository;
import ru.beeline.cxbackend.repository.CJTechOwnerRepository;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceGetFullDtoByIdV3CriteriaTest {

    @Mock
    private CJRepository cjRepository;
    @Mock
    private CJStepRepository cjStepRepository;
    @Mock
    private CJTechOwnerRepository cjTechOwnerRepository;
    @Mock
    private CJCategoryRepository cjCategoryRepository;
    @Mock
    private CJCriteriaValueRepository cjCriteriaValueRepository;
    @Mock
    private CJCriteriaRepository cjCriteriaRepository;
    @Mock
    private ModelMapper modelMapper;
    @Mock
    private BiStepImplementationsService biStepImplementationsService;

    @InjectMocks
    private CJService service;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void getFullDtoByIdV3_withCriteria_returnsCriteriaBlock() {
        CJ cj = cj(2159L);
        CJCriteriaValue value = new CJCriteriaValue();
        value.setId(10L);
        value.setCjId(2159L);
        value.setCriteriaId(1);
        value.setValue(new BigDecimal("3.52"));
        value.setGrade((short) 3);
        value.setComment("Оценка по методике E2E Criticality Calculator");
        ObjectNode details = objectMapper.createObjectNode();
        details.put("candidate", true);
        value.setDetails(details);
        value.setEvaluatedBy(740955L);
        value.setEvaluatedAt(new Date());

        when(cjRepository.findById(2159L)).thenReturn(Optional.of(cj));
        when(cjTechOwnerRepository.findAllByCj_Id(2159L)).thenReturn(List.of());
        when(modelMapper.map(cj, CJFullDtoV3.class)).thenReturn(CJFullDtoV3.builder().id(2159L).build());
        when(cjStepRepository.findAllByCjId(2159L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(2159L)).thenReturn(List.of());
        when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(2159L)).thenReturn(List.of(value));
        when(cjCriteriaRepository.findAllById(anyCollection())).thenReturn(List.of(
                CJCriteria.builder()
                        .id(1)
                        .name("criticality")
                        .description("Критичность")
                        .type("evaluative")
                        .interval(4)
                        .revers(false)
                        .build()
        ));
        doNothing().when(biStepImplementationsService).enrich(any(CJFullDtoV3.class));

        CJFullDtoV3 result = service.getFullDtoByIdV3(2159L);

        assertThat(result.getCriteria()).hasSize(1);
        CjCriteriaValueCardDto item = result.getCriteria().get(0);
        assertThat(item.getId()).isEqualTo(1);
        assertThat(item.getName()).isEqualTo("criticality");
        assertThat(item.getDescription()).isEqualTo("Критичность");
        assertThat(item.getValue()).isEqualByComparingTo("3.52");
        assertThat(item.getGrade()).isEqualTo(3);
        assertThat(item.getComment()).isEqualTo("Оценка по методике E2E Criticality Calculator");
        assertThat(item.getDetails().get("candidate").asBoolean()).isTrue();
        assertThat(item.getEvaluatedBy()).isEqualTo(740955L);
        assertThat(item.getEvaluatedAt()).isNotNull();
    }

    @Test
    void getFullDtoByIdV3_withoutCriteria_returnsEmptyList() {
        CJ cj = cj(2160L);
        when(cjRepository.findById(2160L)).thenReturn(Optional.of(cj));
        when(cjTechOwnerRepository.findAllByCj_Id(2160L)).thenReturn(List.of());
        when(modelMapper.map(cj, CJFullDtoV3.class)).thenReturn(CJFullDtoV3.builder().id(2160L).build());
        when(cjStepRepository.findAllByCjId(2160L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(2160L)).thenReturn(List.of());
        when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(2160L)).thenReturn(List.of());
        doNothing().when(biStepImplementationsService).enrich(any(CJFullDtoV3.class));

        CJFullDtoV3 result = service.getFullDtoByIdV3(2160L);

        assertThat(result.getCriteria()).isNotNull().isEmpty();
        verify(cjCriteriaRepository, never()).findAllById(anyCollection());
    }

    @Test
    void getFullDtoByIdV3_missingCj_returns404Russian() {
        when(cjRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getFullDtoByIdV3(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("CJ с id = 999 не найден");
    }

    @Test
    void getFullDtoByIdV3_deletedCj_returns404Russian() {
        CJ cj = cj(999L);
        cj.setDeletedDate(new Date());
        when(cjRepository.findById(999L)).thenReturn(Optional.of(cj));

        assertThatThrownBy(() -> service.getFullDtoByIdV3(999L))
                .isInstanceOf(NotFoundException.class)
                .hasMessage("CJ с id = 999 не найден");
    }

    private static CJ cj(Long id) {
        return CJ.builder()
                .id(id)
                .name("CJ")
                .links(new HashSet<>())
                .tags(new HashSet<>())
                .build();
    }
}
