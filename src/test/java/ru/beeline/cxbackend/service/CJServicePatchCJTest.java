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
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.client.UserClient;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCategoryRelation;
import ru.beeline.cxbackend.domain.cj.CJLink;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.CJTagsDto;
import ru.beeline.cxbackend.dto.CjResponseDto;
import ru.beeline.cxbackend.dto.LinkDTO;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.exception.ConflictException;
import ru.beeline.cxbackend.mapper.BIMapper;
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

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServicePatchCJTest {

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
    private ModelMapper modelMapper;
    @Mock
    private BIMapper biMapper;
    @Mock
    private UserClient userClient;
    @Mock
    private BiStepImplementationsService biStepImplementationsService;

    @InjectMocks
    private CJService cjService;

    @Test
    void happyPath_updatesClassificationAndCategories() {
        CJ cj = draftCj(10L);
        when(cjTypeRepository.existsById(2L)).thenReturn(true);
        when(cjStatusRepository.existsById(1L)).thenReturn(true);
        CJType type = new CJType();
        type.setId(2L);
        CJStatus status = new CJStatus();
        status.setId(1L);
        when(cjTypeRepository.findById(2L)).thenReturn(java.util.Optional.of(type));
        when(cjStatusRepository.findById(1L)).thenReturn(java.util.Optional.of(status));
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(1L)).thenReturn(true);
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(2L)).thenReturn(true);
        when(cjCategoryRelationRepository.findAllByCjId(10L)).thenReturn(List.of(relation(10L, 9L)));
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(10L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setCjType(2L);
        dto.setCjStatus(1L);
        dto.setDateStartPlan(LocalDate.of(2027, 1, 1));
        dto.setDateEndPlan(null);
        dto.setUserStory("Как клиент я хочу сменить тариф");
        dto.setCategories(List.of(1L, 2L));

        cjService.patchCJ(cj, dto);

        assertThat(cj.getCjType()).isSameAs(type);
        assertThat(cj.getCjStatus()).isSameAs(status);
        assertThat(cj.getDateStartPlan()).isEqualTo(java.sql.Date.valueOf("2027-01-01"));
        assertThat(cj.getDateEndPlan()).isNull();
        assertThat(cj.getUserStory()).isEqualTo("Как клиент я хочу сменить тариф");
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
        CJ cj = draftCj(11L);
        when(cjCategoryRelationRepository.findAllByCjId(11L))
                .thenReturn(List.of(relation(11L, 1L), relation(11L, 2L)));
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(11L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setCategories(List.of());

        cjService.patchCJ(cj, dto);

        verify(cjCategoryRelationRepository).deleteAll(anyList());
        verify(cjCategoryRelationRepository, never()).saveAll(anyList());
        verify(cjRepository).save(cj);
    }

    @Test
    void absentCategories_doesNotTouchRelations() {
        CJ cj = draftCj(12L);
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(12L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setUserPortrait("SME");

        cjService.patchCJ(cj, dto);

        verify(cjCategoryRelationRepository, never()).findAllByCjId(any());
        verify(cjCategoryRelationRepository, never()).deleteAll(anyList());
        verify(cjCategoryRelationRepository, never()).saveAll(anyList());
    }

    @Test
    void nullCjType_clearsType() {
        CJ cj = draftCj(13L);
        CJType existing = new CJType();
        existing.setId(2L);
        cj.setCjType(existing);
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(13L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setCjType(null);

        cjService.patchCJ(cj, dto);

        assertThat(cj.getCjType()).isNull();
        verify(cjRepository).save(cj);
    }

    @Test
    void unknownCategory_400() {
        CJ cj = draftCj(14L);
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(99L)).thenReturn(false);

        CJTagsDto dto = new CJTagsDto();
        dto.setCategories(List.of(99L));

        assertThatThrownBy(() -> cjService.patchCJ(cj, dto))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория с id = 99 не найдена");
    }

    @Test
    void dateEndBeforeStart_400() {
        CJ cj = draftCj(15L);
        cj.setDateStartPlan(java.sql.Date.valueOf("2027-01-10"));

        CJTagsDto dto = new CJTagsDto();
        dto.setDateEndPlan(LocalDate.of(2027, 1, 1));

        assertThatThrownBy(() -> cjService.patchCJ(cj, dto))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Дата вывода из эксплуатации не может быть раньше даты ввода");
    }

    @Test
    void unknownCjType_400() {
        CJ cj = draftCj(16L);
        when(cjTypeRepository.existsById(99L)).thenReturn(false);

        CJTagsDto dto = new CJTagsDto();
        dto.setCjType(99L);

        assertThatThrownBy(() -> cjService.patchCJ(cj, dto))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение типа/статуса с id = 99 не найдено");
    }

    @Test
    void legacyFieldsStillWork_withoutClassification() {
        CJ cj = draftCj(17L);
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(17L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setName("Новое имя");

        cjService.patchCJ(cj, dto);

        assertThat(cj.getName()).isEqualTo("Новое имя");
        verify(cjTypeRepository, never()).existsById(any());
        verify(cjCategoryRelationRepository, never()).findAllByCjId(any());
        verify(cjRepository).save(cj);
    }

    @Test
    void publishedWithoutDraft_throws409() {
        CJ cj = CJ.builder()
                .id(30L)
                .name("published")
                .bDraft(false)
                .tags(new HashSet<>())
                .links(new HashSet<>())
                .build();

        CJTagsDto dto = new CJTagsDto();
        dto.setCategories(List.of());

        assertThatThrownBy(() -> cjService.patchCJ(cj, dto))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Не допускается обработка CJ. Обработка возможна, только в статусе черновика");
    }

    @Test
    void absentLink_doesNotTouchLinks() {
        CJ cj = draftCj(18L);
        CJLink existing = CJLink.builder().id(1).url("https://old").descr("old").cj(cj).build();
        cj.getLinks().add(existing);
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(18L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setUserPortrait("SME");

        cjService.patchCJ(cj, dto);

        assertThat(cj.getLinks()).containsExactly(existing);
    }

    @Test
    void nullLink_doesNotTouchLinks() {
        CJ cj = draftCj(19L);
        CJLink existing = CJLink.builder().id(1).url("https://old").cj(cj).build();
        cj.getLinks().add(existing);
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(19L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setUserPortrait("SME");
        dto.setLink(null);

        cjService.patchCJ(cj, dto);

        assertThat(cj.getLinks()).containsExactly(existing);
    }

    @Test
    void emptyLink_clearsAll() {
        CJ cj = draftCj(20L);
        cj.getLinks().add(CJLink.builder().id(1).url("https://old").cj(cj).build());
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(20L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setLink(List.of());

        cjService.patchCJ(cj, dto);

        assertThat(cj.getLinks()).isEmpty();
        verify(cjRepository, org.mockito.Mockito.atLeastOnce()).save(cj);
        assertThat(cj.getLastModifiedDate()).isNotNull();
    }

    @Test
    void linkArray_replacesAll() {
        CJ cj = draftCj(21L);
        cj.getLinks().add(CJLink.builder().id(1).url("https://old").cj(cj).build());
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());
        when(cjTechOwnerRepository.findAllByCj_Id(21L)).thenReturn(List.of());
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CJTagsDto dto = new CJTagsDto();
        dto.setLink(List.of(
                LinkDTO.builder().url("https://example.com/bfd").descr("БФТ процесса").build(),
                LinkDTO.builder().url("https://example.com/mock").descr(null).build()
        ));

        cjService.patchCJ(cj, dto);

        assertThat(cj.getLinks()).hasSize(2);
        assertThat(cj.getLinks()).extracting(CJLink::getUrl)
                .containsExactlyInAnyOrder("https://example.com/bfd", "https://example.com/mock");
        assertThat(cj.getLastModifiedDate()).isNotNull();
    }

    @Test
    void invalidLinkOnPatch_400_doesNotChange() {
        CJ cj = draftCj(22L);
        CJLink existing = CJLink.builder().id(1).url("https://old").cj(cj).build();
        cj.getLinks().add(existing);

        CJTagsDto dto = new CJTagsDto();
        dto.setLink(List.of(LinkDTO.builder().url("  ").build()));

        assertThatThrownBy(() -> cjService.patchCJ(cj, dto))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Поле url ссылки не может быть пустым");
        assertThat(cj.getLinks()).containsExactly(existing);
        verify(cjRepository, never()).save(any());
    }

    private static CJ draftCj(Long id) {
        return CJ.builder()
                .id(id)
                .name("old")
                .bDraft(true)
                .tags(new HashSet<>())
                .links(new HashSet<>())
                .build();
    }

    private static CJCategoryRelation relation(Long cjId, Long categoryId) {
        CJCategoryRelation relation = new CJCategoryRelation();
        relation.setCjId(cjId);
        relation.setCategoryId(categoryId);
        return relation;
    }
}
