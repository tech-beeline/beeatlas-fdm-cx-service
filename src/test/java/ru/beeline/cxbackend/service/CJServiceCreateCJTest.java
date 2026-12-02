/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.client.UserClient;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.domain.cj.CJCategoryRelation;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.domain.cj.CJLink;
import ru.beeline.cxbackend.dto.CJTagsDto;
import ru.beeline.cxbackend.dto.CjBpmnCreateForm;
import ru.beeline.cxbackend.dto.CjResponseDto;
import ru.beeline.cxbackend.dto.LinkDTO;
import ru.beeline.cxbackend.exception.BadRequestException;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceCreateCJTest {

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

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private CJService cjService;

    @Test
    void create_withClassification_persistsAndReturnsAttributes() {
        when(cjTypeRepository.existsById(2L)).thenReturn(true);
        when(cjStatusRepository.existsById(1L)).thenReturn(true);
        CJType type = type(2L, "TARGET", "Целевая");
        CJStatus status = status(1L, "IN_USE", "В эксплуатации");
        when(cjTypeRepository.findById(2L)).thenReturn(Optional.of(type));
        when(cjStatusRepository.findById(1L)).thenReturn(Optional.of(status));
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(1L)).thenReturn(true);
        when(cjCategoryRelationRepository.findAllByCjId(any())).thenReturn(List.of());
        when(cjTechOwnerRepository.findAllByCj_Id(any())).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(42L)).thenReturn(List.of(category(1L, "Продажи", null)));
        when(cjRepository.saveAndFlush(any(CJ.class))).thenAnswer(inv -> {
            CJ cj = inv.getArgument(0);
            cj.setId(42L);
            return cj;
        });
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());

        CJTagsDto dto = new CJTagsDto();
        dto.setName("Смена тарифа");
        dto.setCjType(2L);
        dto.setCjStatus(1L);
        dto.setDateStartPlan(LocalDate.of(2027, 1, 1));
        dto.setDateEndPlan(null);
        dto.setUserStory("Как клиент я хочу сменить тариф");
        dto.setCategories(List.of(1L));

        CjResponseDto response = cjService.createNewCJ(dto, 123L);

        ArgumentCaptor<CJ> cjCaptor = ArgumentCaptor.forClass(CJ.class);
        verify(cjRepository).saveAndFlush(cjCaptor.capture());
        CJ saved = cjCaptor.getValue();
        assertThat(saved.getCjType()).isSameAs(type);
        assertThat(saved.getCjStatus()).isSameAs(status);
        assertThat(saved.getDateStartPlan()).isEqualTo(java.sql.Date.valueOf("2027-01-01"));
        assertThat(saved.getUserStory()).isEqualTo("Как клиент я хочу сменить тариф");

        ArgumentCaptor<List<CJCategoryRelation>> relCaptor = ArgumentCaptor.forClass(List.class);
        verify(cjCategoryRelationRepository).saveAll(relCaptor.capture());
        assertThat(relCaptor.getValue()).extracting(CJCategoryRelation::getCategoryId).containsExactly(1L);

        assertThat(response.getCjType().getId()).isEqualTo(2L);
        assertThat(response.getCjStatus().getCode()).isEqualTo("IN_USE");
        assertThat(response.getDateStartPlan()).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(response.getUserStory()).isEqualTo("Как клиент я хочу сменить тариф");
        assertThat(response.getCategories()).hasSize(1);
        assertThat(response.getCategories().get(0).getName()).isEqualTo("Продажи");
    }

    @Test
    void create_withoutClassification_ok() {
        when(cjRepository.saveAndFlush(any(CJ.class))).thenAnswer(inv -> {
            CJ cj = inv.getArgument(0);
            cj.setId(7L);
            return cj;
        });
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cjTechOwnerRepository.findAllByCj_Id(7L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(7L)).thenReturn(List.of());
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());

        CJTagsDto dto = new CJTagsDto();
        dto.setName("Без классификации");

        CjResponseDto response = cjService.createNewCJ(dto, 1L);

        verify(cjCategoryRelationRepository, never()).saveAll(anyList());
        assertThat(response.getCjType()).isNull();
        assertThat(response.getCategories()).isEmpty();
    }

    @Test
    void create_emptyCategories_doesNotInsertRelations() {
        when(cjRepository.saveAndFlush(any(CJ.class))).thenAnswer(inv -> {
            CJ cj = inv.getArgument(0);
            cj.setId(8L);
            return cj;
        });
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cjTechOwnerRepository.findAllByCj_Id(8L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(8L)).thenReturn(List.of());
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());

        CJTagsDto dto = new CJTagsDto();
        dto.setName("Пустые категории");
        dto.setCategories(List.of());

        cjService.createNewCJ(dto, 1L);

        verify(cjCategoryRelationRepository, never()).saveAll(anyList());
    }

    @Test
    void create_unknownType_400() {
        when(cjTypeRepository.existsById(99L)).thenReturn(false);

        CJTagsDto dto = new CJTagsDto();
        dto.setName("bad type");
        dto.setCjType(99L);

        assertThatThrownBy(() -> cjService.createNewCJ(dto, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение типа/статуса с id = 99 не найдено");
    }

    @Test
    void create_dateEndBeforeStart_400() {
        CJTagsDto dto = new CJTagsDto();
        dto.setName("bad dates");
        dto.setDateStartPlan(LocalDate.of(2027, 1, 10));
        dto.setDateEndPlan(LocalDate.of(2027, 1, 1));

        assertThatThrownBy(() -> cjService.createNewCJ(dto, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Дата вывода из эксплуатации не может быть раньше даты ввода");
    }

    @Test
    void create_unknownCategory_400() {
        when(cjCategoryRepository.existsByIdAndDeletedDateIsNull(99L)).thenReturn(false);

        CJTagsDto dto = new CJTagsDto();
        dto.setName("bad category");
        dto.setCategories(List.of(99L));

        assertThatThrownBy(() -> cjService.createNewCJ(dto, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Категория с id = 99 не найдена");
    }

    @Test
    void createBpmnDraft_usesTzErrorMessages() {
        CjBpmnCreateForm form = new CjBpmnCreateForm();
        form.setName("BPMN");
        form.setDateStartPlan(LocalDate.of(2027, 2, 1));
        form.setDateEndPlan(LocalDate.of(2027, 1, 1));

        assertThatThrownBy(() -> cjService.createBpmnDraft(form, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Дата вывода из эксплуатации не может быть раньше даты ввода");
    }

    @Test
    void create_withLinks_persistsLinks() {
        when(cjRepository.saveAndFlush(any(CJ.class))).thenAnswer(inv -> {
            CJ cj = inv.getArgument(0);
            cj.setId(50L);
            if (cj.getLinks() == null) {
                cj.setLinks(new HashSet<>());
            }
            return cj;
        });
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cjTechOwnerRepository.findAllByCj_Id(50L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(50L)).thenReturn(List.of());
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());

        CJTagsDto dto = new CJTagsDto();
        dto.setName("С ссылками");
        dto.setLink(List.of(LinkDTO.builder()
                .url("https://example.com/bfd")
                .descr("БФТ процесса")
                .build()));

        cjService.createNewCJ(dto, 1L);

        ArgumentCaptor<CJ> captor = ArgumentCaptor.forClass(CJ.class);
        verify(cjRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        CJ withLinks = captor.getAllValues().stream()
                .filter(cj -> cj.getLinks() != null && !cj.getLinks().isEmpty())
                .findFirst()
                .orElseThrow();
        assertThat(withLinks.getLinks()).hasSize(1);
        CJLink link = withLinks.getLinks().iterator().next();
        assertThat(link.getUrl()).isEqualTo("https://example.com/bfd");
        assertThat(link.getDescr()).isEqualTo("БФТ процесса");
        assertThat(link.getCj()).isSameAs(withLinks);
    }

    @Test
    void create_withoutLinks_ok() {
        when(cjRepository.saveAndFlush(any(CJ.class))).thenAnswer(inv -> {
            CJ cj = inv.getArgument(0);
            cj.setId(51L);
            return cj;
        });
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));
        when(cjTechOwnerRepository.findAllByCj_Id(51L)).thenReturn(List.of());
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(51L)).thenReturn(List.of());
        when(modelMapper.map(any(CJ.class), eq(CjResponseDto.class))).thenReturn(new CjResponseDto());

        CJTagsDto dto = new CJTagsDto();
        dto.setName("Без ссылок");

        cjService.createNewCJ(dto, 1L);

        ArgumentCaptor<CJ> captor = ArgumentCaptor.forClass(CJ.class);
        verify(cjRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        assertThat(captor.getAllValues())
                .allMatch(cj -> cj.getLinks() == null || cj.getLinks().isEmpty());
    }

    @Test
    void create_blankLinkUrl_400() {
        CJTagsDto dto = new CJTagsDto();
        dto.setName("bad link");
        dto.setLink(List.of(LinkDTO.builder().url("   ").descr("x").build()));

        assertThatThrownBy(() -> cjService.createNewCJ(dto, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Поле url ссылки не может быть пустым");
        verify(cjRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_linkUrlTooLong_400() {
        CJTagsDto dto = new CJTagsDto();
        dto.setName("bad link");
        dto.setLink(List.of(LinkDTO.builder().url("x".repeat(4001)).build()));

        assertThatThrownBy(() -> cjService.createNewCJ(dto, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Длина url ссылки не должна превышать 4000 символов");
        verify(cjRepository, never()).saveAndFlush(any());
    }

    @Test
    void create_linkDescrTooLong_400() {
        CJTagsDto dto = new CJTagsDto();
        dto.setName("bad link");
        dto.setLink(List.of(LinkDTO.builder().url("https://ok").descr("d".repeat(51)).build()));

        assertThatThrownBy(() -> cjService.createNewCJ(dto, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Длина descr ссылки не должна превышать 50 символов");
        verify(cjRepository, never()).saveAndFlush(any());
    }

    @Test
    void createBpmnDraft_withLinks_persistsLinks() {
        when(cjRepository.saveAndFlush(any(CJ.class))).thenAnswer(inv -> {
            CJ cj = inv.getArgument(0);
            cj.setId(60L);
            if (cj.getLinks() == null) {
                cj.setLinks(new HashSet<>());
            }
            return cj;
        });
        when(cjRepository.save(any(CJ.class))).thenAnswer(inv -> inv.getArgument(0));

        CjBpmnCreateForm form = new CjBpmnCreateForm();
        form.setName("BPMN with links");
        form.setLink("[{\"url\":\"https://example.com/bfd\",\"descr\":\"БФТ\"}]");

        CJ created = cjService.createBpmnDraft(form, 1L);

        assertThat(created.getLinks()).hasSize(1);
        assertThat(created.getLinks().iterator().next().getUrl()).isEqualTo("https://example.com/bfd");
    }

    @Test
    void createBpmnDraft_invalidLink_doesNotCreate() {
        CjBpmnCreateForm form = new CjBpmnCreateForm();
        form.setName("BPMN");
        form.setLink("[{\"url\":\"\"}]");

        assertThatThrownBy(() -> cjService.createBpmnDraft(form, 1L))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Поле url ссылки не может быть пустым");
        verify(cjRepository, never()).saveAndFlush(any());
    }

    @Test
    void parseLinkJson_invalid_400() {
        assertThatThrownBy(() -> cjService.parseLinkJson("{not-json"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Некорректный формат поля link");
    }

    private static CJType type(Long id, String code, String name) {
        CJType type = new CJType();
        type.setId(id);
        type.setCode(code);
        type.setName(name);
        return type;
    }

    private static CJStatus status(Long id, String code, String name) {
        CJStatus status = new CJStatus();
        status.setId(id);
        status.setCode(code);
        status.setName(name);
        return status;
    }

    private static CJCategory category(Long id, String name, Long parentId) {
        CJCategory category = new CJCategory();
        category.setId(id);
        category.setName(name);
        category.setParentId(parentId);
        return category;
    }
}
