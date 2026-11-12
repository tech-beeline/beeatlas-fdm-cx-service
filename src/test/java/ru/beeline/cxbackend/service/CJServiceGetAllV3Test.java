package ru.beeline.cxbackend.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;
import ru.beeline.cxbackend.domain.cj.CJ;
import ru.beeline.cxbackend.domain.cj.CJTag;
import ru.beeline.cxbackend.dto.CjPageDto;
import ru.beeline.cxbackend.dto.CjResponseDtoV2;
import ru.beeline.cxbackend.exception.BadRequestException;
import ru.beeline.cxbackend.repository.CJCategoryRelationRepository;
import ru.beeline.cxbackend.repository.CJRepository;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CJServiceGetAllV3Test {

    @Mock
    private CJRepository cjRepository;

    @Mock
    private CJCategoryRelationRepository cjCategoryRelationRepository;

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
    void search_matchesNameOrUniqueIdent() {
        when(cjRepository.findAllByNameContainsIgnoreCase("sale")).thenReturn(List.of(
                cj(2L, "Sale", "other", false, null)
        ));
        when(cjRepository.findAllByUniqueIdentContainsIgnoreCase("sale")).thenReturn(List.of(
                cj(5L, "Другое", "pre-SALE", false, null)
        ));

        CjPageDto page = page(null, "ALL", "sale", null, null, null, null, null, null);

        assertThat(page.getTotal()).isEqualTo(2);
        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(5L, 2L);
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
    void categories_orByRelation() {
        when(cjRepository.findAllByNameContainsIgnoreCase("")).thenReturn(List.of(
                cj(3L, "a", null, false, null),
                cj(2L, "b", null, false, null),
                cj(1L, "c", null, false, null)
        ));
        when(cjCategoryRelationRepository.findCjIdsByCategoryIdIn(List.of(10L, 20L)))
                .thenReturn(List.of(3L, 1L));

        CjPageDto page = page(null, "ALL", "", null, null, null, List.of(10L, 20L), null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(3L, 1L);
        verify(cjCategoryRelationRepository).findCjIdsByCategoryIdIn(List.of(10L, 20L));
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
    void combinedFilters_useAnd() {
        CJ match = withTags(cj(5L, "sale", null, false, 9L), "billing");
        match.setBpmn(true);
        match.setDashboardLink("https://dash");

        CJ wrongTag = withTags(cj(4L, "sale", null, false, 9L), "other");
        wrongTag.setBpmn(true);
        wrongTag.setDashboardLink("https://dash");

        when(cjRepository.findAllByNameContainsIgnoreCase("sale")).thenReturn(List.of(match, wrongTag));
        when(cjRepository.findAllByUniqueIdentContainsIgnoreCase("sale")).thenReturn(List.of());
        when(cjCategoryRelationRepository.findCjIdsByCategoryIdIn(List.of(7L))).thenReturn(List.of(5L));

        CjPageDto page = page(9L, "PUBLIC", "sale", true, true, List.of("billing"), List.of(7L), null, null);

        assertThat(page.getItems()).extracting(CjResponseDtoV2::getId).containsExactly(5L);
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
        return service.getAllv3(idProduct, sample, search, bpmn, hasDashboard, tags, categories, limit, offset);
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
