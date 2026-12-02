/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.beeline.cxbackend.client.UserClient;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCategoryRelation;
import ru.beeline.cxbackend.domain.cj.CJTechOwner;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.AuthUserDto;
import ru.beeline.cxbackend.dto.CjAttributesPatchDto;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.NotFoundException;
import ru.beeline.cxbackend.repository.BIInCJStepRepository;
import ru.beeline.cxbackend.repository.BusinessInteractionRepository;
import ru.beeline.cxbackend.repository.CJCategoryRelationRepository;
import ru.beeline.cxbackend.repository.CJCategoryRepository;
import ru.beeline.cxbackend.repository.CJRepository;
import ru.beeline.cxbackend.repository.CJStatusRepository;
import ru.beeline.cxbackend.repository.CJStepRepository;
import ru.beeline.cxbackend.repository.CJTagRepository;
import ru.beeline.cxbackend.repository.CJTechOwnerRepository;
import ru.beeline.cxbackend.repository.CJTypeRepository;
import ru.beeline.cxbackend.mapper.BIMapper;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServicePatchAttributesTest {

    @Mock
    private CJRepository cjRepository;
    @Mock
    private BusinessInteractionRepository biRepository;
    @Mock
    private CJStepRepository cjStepRepository;
    @Mock
    private BIInCJStepRepository biInCJStepRepository;
    @Mock
    private CJTagRepository cjTagRepository;
    @Mock
    private CJCategoryRelationRepository cjCategoryRelationRepository;
    @Mock
    private CJCategoryRepository cjCategoryRepository;
    @Mock
    private CJTechOwnerRepository cjTechOwnerRepository;
    @Mock
    private CJTypeRepository cjTypeRepository;
    @Mock
    private CJStatusRepository cjStatusRepository;
    @Mock
    private org.modelmapper.ModelMapper modelMapper;
    @Mock
    private BIMapper biMapper;
    @Mock
    private UserClient userClient;
    @Mock
    private BiStepImplementationsService biStepImplementationsService;

    @InjectMocks
    private CJService cjService;

    @Test
    void happyPath_updatesNameAndCategories() {
        CJ cj = baseCj(10L);
        when(cjRepository.findById(10L)).thenReturn(Optional.of(cj));
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(1L)).thenReturn(true);
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(2L)).thenReturn(true);
        when(cjCategoryRelationRepository.findAllByCjId(10L)).thenReturn(List.of(relation(10L, 9L)));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setName("Смена тарифа");
        dto.setCategories(List.of(1L, 2L));

        cjService.patchAttributes(10L, dto, 7L);

        assertThat(cj.getName()).isEqualTo("Смена тарифа");
        verify(cjRepository).save(cj);
        ArgumentCaptor<List<CJCategoryRelation>> captor = ArgumentCaptor.forClass(List.class);
        verify(cjCategoryRelationRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).extracting(CJCategoryRelation::getCategoryId)
                .containsExactlyInAnyOrder(1L, 2L);
        verify(cjCategoryRelationRepository).deleteAll(anyList());
        verify(cjStepRepository, never()).save(any());
    }

    @Test
    void emptyCategories_clearsAll() {
        CJ cj = baseCj(11L);
        when(cjRepository.findById(11L)).thenReturn(Optional.of(cj));
        when(cjCategoryRelationRepository.findAllByCjId(11L))
                .thenReturn(List.of(relation(11L, 1L), relation(11L, 2L)));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setCategories(List.of());

        cjService.patchAttributes(11L, dto, 7L);

        verify(cjCategoryRelationRepository).deleteAll(anyList());
        verify(cjCategoryRelationRepository, never()).saveAll(anyList());
    }

    @Test
    void absentCategories_doesNotTouchRelations() {
        CJ cj = baseCj(12L);
        when(cjRepository.findById(12L)).thenReturn(Optional.of(cj));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setUserPortrait("SME");

        cjService.patchAttributes(12L, dto, 7L);

        verify(cjCategoryRelationRepository, never()).findAllByCjId(any());
        verify(cjCategoryRelationRepository, never()).deleteAll(anyList());
        verify(cjCategoryRelationRepository, never()).saveAll(anyList());
    }

    @Test
    void emptyTechOwners_clearsAll() {
        CJ cj = baseCj(13L);
        when(cjRepository.findById(13L)).thenReturn(Optional.of(cj));
        when(cjTechOwnerRepository.findAllByCj_Id(13L)).thenReturn(List.of(
                CJTechOwner.builder().id(1L).cj(cj).idUserProfile(201L).build()
        ));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setTechOwners(List.of());

        cjService.patchAttributes(13L, dto, 7L);

        verify(cjTechOwnerRepository).deleteAll(anyList());
        verify(cjTechOwnerRepository, never()).saveAll(anyList());
    }

    @Test
    void unknownCategory_400() {
        CJ cj = baseCj(14L);
        when(cjRepository.findById(14L)).thenReturn(Optional.of(cj));
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(99L)).thenReturn(false);

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setCategories(List.of(99L));

        assertThatThrownBy(() -> cjService.patchAttributes(14L, dto, 7L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория с id = 99 не найдена");
    }

    @Test
    void dateEndBeforeStart_400() {
        CJ cj = baseCj(15L);
        cj.setDateStartPlan(date(2027, 1, 10));
        when(cjRepository.findById(15L)).thenReturn(Optional.of(cj));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setDateEndPlan(java.time.LocalDate.of(2027, 1, 1));

        assertThatThrownBy(() -> cjService.patchAttributes(15L, dto, 7L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("dateEndPlan");
    }

    @Test
    void unknownCj_404() {
        when(cjRepository.findById(404L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cjService.patchAttributes(404L, new CjAttributesPatchDto(), 7L))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void techOwnersValidatedAgainstUserClient() {
        CJ cj = baseCj(16L);
        when(cjRepository.findById(16L)).thenReturn(Optional.of(cj));
        when(userClient.getUsersByIds(List.of(201L, 202L))).thenReturn(List.of(new AuthUserDto()));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setTechOwners(List.of(201L, 202L));

        assertThatThrownBy(() -> cjService.patchAttributes(16L, dto, 7L))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("тех");
    }

    @Test
    void planDatesStoredAsCalendarDay() {
        CJ cj = baseCj(18L);
        when(cjRepository.findById(18L)).thenReturn(Optional.of(cj));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setDateStartPlan(java.time.LocalDate.of(2026, 12, 1));
        dto.setDateEndPlan(java.time.LocalDate.of(2026, 12, 1));

        cjService.patchAttributes(18L, dto, 7L);

        assertThat(cj.getDateStartPlan()).isEqualTo(java.sql.Date.valueOf("2026-12-01"));
        assertThat(cj.getDateEndPlan()).isEqualTo(java.sql.Date.valueOf("2026-12-01"));
    }

    @Test
    void cjTypeResolvedFromDictionary() {
        CJ cj = baseCj(17L);
        when(cjRepository.findById(17L)).thenReturn(Optional.of(cj));
        when(cjTypeRepository.existsById(2L)).thenReturn(true);
        CJType type = new CJType();
        type.setId(2L);
        when(cjTypeRepository.findById(2L)).thenReturn(Optional.of(type));

        CjAttributesPatchDto dto = new CjAttributesPatchDto();
        dto.setCjType(2L);

        cjService.patchAttributes(17L, dto, 7L);

        assertThat(cj.getCjType()).isSameAs(type);
        verify(cjRepository).save(cj);
    }

    private static CJ baseCj(Long id) {
        return CJ.builder()
                .id(id)
                .name("old")
                .tags(new HashSet<>())
                .build();
    }

    private static CJCategoryRelation relation(Long cjId, Long categoryId) {
        CJCategoryRelation relation = new CJCategoryRelation();
        relation.setCjId(cjId);
        relation.setCategoryId(categoryId);
        return relation;
    }

    @SuppressWarnings("deprecation")
    private static Date date(int year, int month, int day) {
        return new Date(year - 1900, month - 1, day);
    }
}
