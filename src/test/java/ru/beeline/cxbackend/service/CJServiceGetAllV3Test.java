package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJCategory;
import ru.beeline.cxbackend.domain.cj.CJCriteria;
import ru.beeline.cxbackend.domain.cj.CJCriteriaValue;
import ru.beeline.cxbackend.domain.cj.CJStatus;
import ru.beeline.cxbackend.domain.cj.CJTag;
import ru.beeline.cxbackend.domain.cj.CJType;
import ru.beeline.cxbackend.dto.CjPageDto;
import ru.beeline.cxbackend.dto.CjResponseDtoV2;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.repository.CJCategoryRelationRepository;
import ru.beeline.cxbackend.repository.CJCategoryRepository;
import ru.beeline.cxbackend.repository.CJCriteriaRepository;
import ru.beeline.cxbackend.repository.CJCriteriaValueRepository;
import ru.beeline.cxbackend.repository.CJRepository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceGetAllV3Test {

    @Mock
    private CJRepository cjRepository;

    @Mock
    private CJCategoryRelationRepository cjCategoryRelationRepository;

    @Mock
    private CJCategoryRepository cjCategoryRepository;

    @Mock
    private CJCriteriaRepository cjCriteriaRepository;

    @Mock
    private CJCriteriaValueRepository cjCriteriaValueRepository;

    @Mock
    private ModelMapper modelMapper;

    @InjectMocks
    private CJService service;

    @BeforeEach
    void mapIdAndName() {
        lenient().when(modelMapper.map(any(CJ.class), eq(CjResponseDtoV2.class))).thenAnswer(invocation -> {
            CJ cj = invocation.getArgument(0);
            CjResponseDtoV2 dto = new CjResponseDtoV2();
            dto.setId(cj.getId());
            dto.setName(cj.getName());
            dto.setUniqueIdent(cj.getUniqueIdent());
            return dto;
        });
        lenient().when(cjCategoryRepository.findActiveIdsByParentId(anyLong())).thenReturn(List.of());
        lenient().when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(anyLong())).thenReturn(List.of());
        lenient().when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(anyLong())).thenReturn(List.of());
    }

    @Test
    void page_limitAndNextOffset_doNotRepeatIds() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(1L, "a", null, false, null),
                cj(12L, "b", null, false, null),
                cj(7L, "c", null, false, null)
        ));

        CjPageDto first = page(null, "ALL", "", null, null, null, null, "2", "0");
        CjPageDto second = page(null, "ALL", "", null, null, null, null, "2", "2");

        assertThat(first.getTotal()).isEqualTo(3);
        assertThat(first.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(12L, 7L);
        assertThat(second.getTotal()).isEqualTo(3);
        assertThat(second.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(1L);
    }

    @Test
    void search_usesPatternForNameUniqueIdentAndId() {
        when(cjRepository.findAllBySearchPattern("%sale%")).thenReturn(List.of(
                cj(2L, "Sale", "other", false, null),
                cj(5L, "Другое", "pre-SALE", false, null),
                cj(15L, "by id", "CJ.15", false, null)
        ));

        CjPageDto page = page(null, "ALL", "  sale  ", null, null, null, null, null, null);

        assertThat(page.getTotal()).isEqualTo(3);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(15L, 5L, 2L);
        verify(cjRepository).findAllBySearchPattern("%sale%");
        verify(cjRepository, never()).findAllByNameContainsIgnoreCase(any());
    }

    @Test
    void blankSearch_doesNotFilter() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(3L, "a", "CJ.3", false, null)
        ));

        CjPageDto page = page(null, "ALL", "   ", null, null, null, null, null, null);

        assertThat(page.getTotal()).isEqualTo(1);
        verify(cjRepository).findAllByNameContainsIgnoreCase("");
        verify(cjRepository, never()).findAllBySearchPattern(any());
    }

    @Test
    void filters_applyBeforeSlice() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(3L, "a", null, false, 9L),
                deleted(cj(8L, "b", null, false, 9L)),
                cj(4L, "c", null, true, 9L),
                cj(6L, "d", null, false, 1L)
        ));

        CjPageDto page = page(9L, "PUBLIC", "", null, null, null, null, "10", "0");

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L);
    }

    @Test
    void withoutLimitAndOffset_returnsWholeList() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(2L, "a", null, false, null),
                cj(4L, "b", null, false, null)
        ));

        CjPageDto page = page(null, "ALL", "", null, null, null, null, null, null);

        assertThat(page.getTotal()).isEqualTo(2);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(4L, 2L);
    }

    @Test
    void offsetBeyondTotal_returnsEmptyItems() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(2L, "a", null, false, null)
        ));

        CjPageDto page = page(null, "ALL", "", null, null, null, null, "10", "5");

        assertThat(page.getTotal()).isEqualTo(1);
        assertThat(page.getItems()).isEmpty();
    }

    @Test
    void invalidLimitAndOffset_return400() {
        assertThatThrownBy(() -> page(null, "ALL", "", null, null, null, null, "0", "0"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("limit должен быть целым числом от 1");
        assertThatThrownBy(() -> page(null, "ALL", "", null, null, null, null, "1", "-1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("offset должен быть целым числом от 0");
        assertThatThrownBy(() -> page(null, "ALL", "", null, null, null, null, "1.5", "0"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("limit должен быть целым числом от 1");
    }

    @Test
    void bpmnTrue_returnsOnlyBpmn() {
        CJ bpmn = cj(3L, "bpmn", null, false, null);
        bpmn.setBpmn(true);
        CJ atlas = cj(2L, "atlas", null, false, null);
        atlas.setBpmn(false);
        CJ unknown = cj(1L, "unknown", null, false, null);

        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(bpmn, atlas, unknown));

        CjPageDto page = page(null, "ALL", "", true, null, null, null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L);
    }

    @Test
    void bpmnFalse_returnsOnlyBeeAtlas() {
        CJ bpmn = cj(3L, "bpmn", null, false, null);
        bpmn.setBpmn(true);
        CJ atlas = cj(2L, "atlas", null, false, null);
        atlas.setBpmn(false);
        CJ unknown = cj(1L, "unknown", null, false, null);

        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(bpmn, atlas, unknown));

        CjPageDto page = page(null, "ALL", "", false, null, null, null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(2L, 1L);
    }

    @Test
    void hasDashboardTrue_returnsOnlyNonEmptyLink() {
        CJ withLink = cj(3L, "a", null, false, null);
        withLink.setDashboardLink("https://dash");
        CJ blank = cj(2L, "b", null, false, null);
        blank.setDashboardLink("  ");
        CJ empty = cj(1L, "c", null, false, null);
        empty.setDashboardLink("");
        CJ absent = cj(4L, "d", null, false, null);

        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(withLink, blank, empty, absent));

        CjPageDto page = page(null, "ALL", "", null, true, null, null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L);
    }

    @Test
    void hasDashboardFalse_doesNotRestrict() {
        CJ withLink = cj(2L, "a", null, false, null);
        withLink.setDashboardLink("https://dash");
        CJ without = cj(1L, "b", null, false, null);

        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(withLink, without));

        CjPageDto page = page(null, "ALL", "", null, false, null, null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(2L, 1L);
    }

    @Test
    void tags_orExactCaseSensitive_ignoresEmptyValues() {
        CJ billing = withTags(cj(3L, "a", null, false, null), "billing");
        CJ checkout = withTags(cj(2L, "b", null, false, null), "Checkout");
        CJ other = withTags(cj(1L, "c", null, false, null), "other");

        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(billing, checkout, other));

        CjPageDto page = page(null, "ALL", "", null, null, List.of("billing", "", "Checkout"), null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L, 2L);
    }

    @Test
    void tags_emptyList_doesNotRestrict() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(1L, "a", null, false, null)
        ));

        CjPageDto page = page(null, "ALL", "", null, null, List.of("", ""), null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(1L);
    }

    @Test
    void categories_andByRelation() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(3L, "a", null, false, null),
                cj(2L, "b", null, false, null),
                cj(1L, "c", null, false, null)
        ));
        when(cjCategoryRepository.findActiveIdsByParentId(10L)).thenReturn(List.of());
        when(cjCategoryRepository.findActiveIdsByParentId(20L)).thenReturn(List.of());
        when(cjCategoryRelationRepository.findCjIdsByCategoryIdIn(anyCollection()))
                .thenAnswer(invocation -> {
                    Collection<Long> ids = invocation.getArgument(0);
                    if (ids.contains(10L)) {
                        return List.of(3L, 1L, 2L);
                    }
                    if (ids.contains(20L)) {
                        return List.of(3L, 1L);
                    }
                    return List.of();
                });

        CjPageDto page = page(null, "ALL", "", null, null, null, List.of(10L, 20L), null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L, 1L);
        verify(cjCategoryRelationRepository, times(2)).findCjIdsByCategoryIdIn(anyCollection());
    }

    @Test
    void categories_expandsDescendants() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(3L, "parent-link", null, false, null),
                cj(2L, "child-link", null, false, null),
                cj(1L, "other", null, false, null)
        ));
        when(cjCategoryRepository.findActiveIdsByParentId(10L)).thenReturn(List.of(11L));
        when(cjCategoryRepository.findActiveIdsByParentId(11L)).thenReturn(List.of());
        when(cjCategoryRelationRepository.findCjIdsByCategoryIdIn(anyCollection()))
                .thenAnswer(invocation -> {
                    Collection<Long> ids = invocation.getArgument(0);
                    assertThat(ids).containsExactlyInAnyOrder(10L, 11L);
                    return List.of(2L);
                });

        CjPageDto page = page(null, "ALL", "", null, null, null, List.of(10L), null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(2L);
    }

    @Test
    void categories_empty_doesNotCallRepository() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(1L, "a", null, false, null)
        ));

        CjPageDto page = page(null, "ALL", "", null, null, null, List.of(), null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(1L);
        verify(cjCategoryRelationRepository, never()).findCjIdsByCategoryIdIn(any());
    }

    @Test
    void items_includeCategoriesAndClassification() {
        CJ cj = cj(5L, "sale", null, false, null);
        cj.setCjType(CJType.builder().id(2L).code("TARGET").name("Целевая").build());
        cj.setCjStatus(CJStatus.builder().id(1L).code("IN_USE").name("В эксплуатации").build());
        cj.setUserStory("story");
        cj.setDateStartPlan(new Date(0));

        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(cj));
        when(cjCategoryRepository.findAllByCjIdOrderByIdAsc(5L)).thenReturn(List.of(
                CJCategory.builder().id(1L).name("Продажи").parentId(null).build()
        ));

        CjPageDto page = page(null, "ALL", "", null, null, null, null, null, null);

        CjResponseDtoV2 item = page.getItems().get(0);
        assertThat(item.getCjType().getCode()).isEqualTo("TARGET");
        assertThat(item.getCjStatus().getCode()).isEqualTo("IN_USE");
        assertThat(item.getUserStory()).isEqualTo("story");
        assertThat(item.getDateStartPlan()).isNotNull();
        assertThat(item.getCategories()).hasSize(1);
        assertThat(item.getCategories().get(0).getName()).isEqualTo("Продажи");
    }

    @Test
    void combinedFilters_useAnd() {
        CJ match = withTags(cj(5L, "sale", null, false, 9L), "billing");
        match.setBpmn(true);
        match.setDashboardLink("https://dash");

        CJ wrongTag = withTags(cj(4L, "sale", null, false, 9L), "other");
        wrongTag.setBpmn(true);
        wrongTag.setDashboardLink("https://dash");

        when(cjRepository.findAllBySearchPattern("%sale%")).thenReturn(List.of(match, wrongTag));
        when(cjCategoryRelationRepository.findCjIdsByCategoryIdIn(anyCollection())).thenReturn(List.of(5L));

        CjPageDto page = page(9L, "PUBLIC", "sale", true, true, List.of("billing"), List.of(7L), null, null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(5L);
    }

    @Test
    void criticality_gradesFilter_appliesBeforeSlice() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(5L, "a", null, false, null),
                cj(4L, "b", null, false, null),
                cj(3L, "c", null, false, null)
        ));
        when(cjCriteriaRepository.findByNameIgnoreCase("criticality")).thenReturn(Optional.of(criticalityCriteria()));
        when(cjCriteriaValueRepository.findCjIdsByCriteriaIdAndGradeIn(eq(1), anyCollection()))
                .thenReturn(List.of(5L, 3L));

        CjPageDto page = page(null, "ALL", "", null, null, null, null, "3,4", "1", "0");

        assertThat(page.getTotal()).isEqualTo(2);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(5L);
    }

    @Test
    void criticality_none_returnsOnlyUnevaluated() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(5L, "a", null, false, null),
                cj(4L, "b", null, false, null)
        ));
        when(cjCriteriaRepository.findByNameIgnoreCase("criticality")).thenReturn(Optional.of(criticalityCriteria()));
        when(cjCriteriaValueRepository.findCjIdsByCriteriaId(1)).thenReturn(List.of(5L));

        CjPageDto page = page(null, "ALL", "", null, null, null, null, "none", null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(4L);
    }

    @Test
    void criticality_noneWithGrade_returns400() {
        when(cjCriteriaRepository.findByNameIgnoreCase("criticality")).thenReturn(Optional.of(criticalityCriteria()));

        assertThatThrownBy(() -> page(null, "ALL", "", null, null, null, null, "none,3", null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Параметр criticality: none нельзя комбинировать со значениями grade");
    }

    @Test
    void criticality_outOfRange_returns400() {
        when(cjCriteriaRepository.findByNameIgnoreCase("criticality")).thenReturn(Optional.of(criticalityCriteria()));

        assertThatThrownBy(() -> page(null, "ALL", "", null, null, null, null, "5", null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Значение критичности должно быть из диапазона 1–4");
    }

    @Test
    void items_includeCriteriaBlock() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(5L, "sale", null, false, null)
        ));
        CJCriteriaValue value = new CJCriteriaValue();
        value.setCjId(5L);
        value.setCriteriaId(1);
        value.setValue(new BigDecimal("3.52"));
        value.setGrade((short) 3);
        when(cjCriteriaValueRepository.findByCjIdOrderByCriteriaIdAsc(5L)).thenReturn(List.of(value));
        when(cjCriteriaRepository.findAllById(anyCollection())).thenReturn(List.of(criticalityCriteria()));

        CjPageDto page = page(null, "ALL", "", null, null, null, null, null, null, null);

        assertThat(page.getItems().get(0).getCriteria()).hasSize(1);
        assertThat(page.getItems().get(0).getCriteria().get(0).getName()).isEqualTo("criticality");
        assertThat(page.getItems().get(0).getCriteria().get(0).getGrade()).isEqualTo(3);
        assertThat(page.getItems().get(0).getCriteria().get(0).getValue()).isEqualByComparingTo("3.52");
    }

    private CjPageDto page(Long idProduct,
                           String sample,
                           String search,
                           Boolean bpmn,
                           Boolean hasDashboard,
                           List<String> tags,
                           List<Long> categories,
                           String limit,
                           String offset) {
        return page(idProduct, sample, search, bpmn, hasDashboard, tags, categories, null, limit, offset);
    }

    private CjPageDto page(Long idProduct,
                           String sample,
                           String search,
                           Boolean bpmn,
                           Boolean hasDashboard,
                           List<String> tags,
                           List<Long> categories,
                           String criticality,
                           String limit,
                           String offset) {
        return service.getAllv3(idProduct, sample, search, bpmn, hasDashboard, tags, categories,
                criticality, limit, offset);
    }

    private static CJCriteria criticalityCriteria() {
        return CJCriteria.builder()
                .id(1)
                .name("criticality")
                .description("Критичность")
                .type("evaluative")
                .interval(4)
                .revers(false)
                .build();
    }

    private static CJ cj(Long id, String name, String uniqueIdent, boolean draft, Long productId) {
        CJ cj = new CJ();
        cj.setId(id);
        cj.setName(name);
        cj.setUniqueIdent(uniqueIdent);
        cj.setBDraft(draft);
        cj.setIdProductExt(productId);
        return cj;
    }

    private static CJ withTags(CJ cj, String... names) {
        Set<CJTag> tags = new HashSet<>();
        for (String name : names) {
            CJTag tag = new CJTag();
            tag.setName(name);
            tags.add(tag);
        }
        cj.setTags(tags);
        return cj;
    }

    private static CJ deleted(CJ cj) {
        cj.setDeletedDate(new Date());
        return cj;
    }
}
