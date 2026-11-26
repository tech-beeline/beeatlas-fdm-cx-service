package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.CJFullDtoV3;
import ru.beeline.cxbackend.dto.CjCategoryDto;
import ru.beeline.cxbackend.repository.CJCategoryRepository;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;
import ru.beeline.cxbackend.repository.CJCriteriaValueRepository;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJStepRepository;
import ru.beeline.cxbackend.repository.CJTechOwnerRepository;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceGetFullDtoByIdV3CategoriesTest {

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

    @Test
    void getFullDtoByIdV3_withCategories_returnsCategories() {
        CJ cj = cj(7L);
        when(cjRepository.findById(7L)).thenReturn(Optional.of(cj));
        when(cjTechOwnerRepository.findAllByCj_Id(7L)).thenReturn(List.of());
        when(modelMapper.map(cj, CJFullDtoV3.class)).thenReturn(CJFullDtoV3.builder().id(7L).build());
        when(cjStepRepository.findAllByCjId(7L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(7L)).thenReturn(List.of(
                category(1L, "Продажи", null),
                category(3L, "Розница", 1L)
        ));
        when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(7L)).thenReturn(List.of());
        doNothing().when(biStepImplementationsService).enrich(any(CJFullDtoV3.class));

        CJFullDtoV3 result = service.getFullDtoByIdV3(7L);

        assertThat(result.getCategories()).extracting(CjCategoryDto::getId).containsExactly(1L, 3L);
        assertThat(result.getCategories()).extracting(CjCategoryDto::getName)
                .containsExactly("Продажи", "Розница");
        assertThat(result.getCategories()).extracting(CjCategoryDto::getParentId)
                .containsExactly(null, 1L);
        verify(cjCategoryRepository).findAllByCjIdOrderByIdAsc(7L);
        verify(biStepImplementationsService).enrich(result);
    }

    @Test
    void getFullDtoByIdV3_withoutCategories_returnsEmptyList() {
        CJ cj = cj(8L);
        when(cjRepository.findById(8L)).thenReturn(Optional.of(cj));
        when(cjTechOwnerRepository.findAllByCj_Id(8L)).thenReturn(List.of());
        when(modelMapper.map(cj, CJFullDtoV3.class)).thenReturn(CJFullDtoV3.builder().id(8L).build());
        when(cjStepRepository.findAllByCjId(8L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(8L)).thenReturn(List.of());
        when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(8L)).thenReturn(List.of());
        doNothing().when(biStepImplementationsService).enrich(any(CJFullDtoV3.class));

        CJFullDtoV3 result = service.getFullDtoByIdV3(8L);

        assertThat(result.getCategories()).isNotNull().isEmpty();
        verify(cjCategoryRepository).findAllByCjIdOrderByIdAsc(eq(8L));
    }

    @Test
    void getFullDtoByIdV3_returnsClassificationAttributes() {
        CJ cj = cj(9L);
        cj.setCjType(CJType.builder().id(2L).code("TARGET").name("Целевая").build());
        cj.setCjStatus(CJStatus.builder().id(1L).code("IN_USE").name("В эксплуатации").build());
        cj.setDateStartPlan(new Date(0));
        cj.setUserStory("story");

        when(cjRepository.findById(9L)).thenReturn(Optional.of(cj));
        when(cjTechOwnerRepository.findAllByCj_Id(9L)).thenReturn(List.of());
        when(modelMapper.map(cj, CJFullDtoV3.class)).thenReturn(CJFullDtoV3.builder().id(9L).build());
        when(cjStepRepository.findAllByCjId(9L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(9L)).thenReturn(List.of());
        when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(9L)).thenReturn(List.of());
        doNothing().when(biStepImplementationsService).enrich(any(CJFullDtoV3.class));

        CJFullDtoV3 result = service.getFullDtoByIdV3(9L);

        assertThat(result.getCjType().getId()).isEqualTo(2L);
        assertThat(result.getCjType().getCode()).isEqualTo("TARGET");
        assertThat(result.getCjStatus().getCode()).isEqualTo("IN_USE");
        assertThat(result.getDateStartPlan()).isNotNull();
        assertThat(result.getDateEndPlan()).isNull();
        assertThat(result.getUserStory()).isEqualTo("story");
    }

    private static CJ cj(Long id) {
        return CJ.builder()
                .id(id)
                .name("CJ")
                .links(new HashSet<>())
                .tags(new HashSet<>())
                .build();
    }

    private static CJCategory category(Long id, String name, Long parentId) {
        return CJCategory.builder().id(id).name(name).parentId(parentId).build();
    }
}
